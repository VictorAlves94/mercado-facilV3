package com.mercadofacil.fiscal;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.crypto.dsig.CanonicalizationMethod;
import javax.xml.crypto.dsig.DigestMethod;
import javax.xml.crypto.dsig.Reference;
import javax.xml.crypto.dsig.SignatureMethod;
import javax.xml.crypto.dsig.SignedInfo;
import javax.xml.crypto.dsig.Transform;
import javax.xml.crypto.dsig.XMLSignature;
import javax.xml.crypto.dsig.XMLSignatureFactory;
import javax.xml.crypto.dsig.dom.DOMSignContext;
import javax.xml.crypto.dsig.keyinfo.KeyInfo;
import javax.xml.crypto.dsig.keyinfo.KeyInfoFactory;
import javax.xml.crypto.dsig.keyinfo.X509Data;
import javax.xml.crypto.dsig.spec.C14NMethodParameterSpec;
import javax.xml.crypto.dsig.spec.TransformParameterSpec;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.Enumeration;
import java.util.List;

/**
 * Assinatura XMLDSig (enveloped, RSA-SHA1 conforme o Manual de Orientação
 * do Contribuinte da NF-e/NFC-e) usando apenas a JDK — sem dependência nova.
 * O certificado A1 (PKCS12/.pfx) e a senha vêm do ambiente, por loja.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AssinadorXmlDsig implements AssinadorXml {

    private final SegredosFiscais segredos;

    @Override
    public boolean certificadoConfigurado(Long lojaId) {
        return segredos.certificadoConfigurado(lojaId);
    }

    @Override
    public Resultado assinar(Long lojaId, String xml) {
        if (!certificadoConfigurado(lojaId)) {
            return new Resultado(Status.AGUARDANDO_CERTIFICADO, xml,
                    "Aguardando certificado digital A1 da loja para assinar a nota.");
        }
        try {
            KeyStore keyStore = carregarCertificado(lojaId);
            String alias = primeiroAliasComChave(keyStore);
            char[] senha = segredos.senhaCertificado(lojaId).toCharArray();
            PrivateKey chavePrivada = (PrivateKey) keyStore.getKey(alias, senha);
            X509Certificate certificado = (X509Certificate) keyStore.getCertificate(alias);

            Document documento = parse(xml);
            // infNFe (nota), infEvento (cancelamento) ou infInut (inutilização)
            Element infNFe = null;
            for (String tag : new String[]{"infNFe", "infEvento", "infInut"}) {
                if (documento.getElementsByTagName(tag).getLength() > 0) {
                    infNFe = (Element) documento.getElementsByTagName(tag).item(0);
                    break;
                }
            }
            if (infNFe == null) {
                return new Resultado(Status.ERRO_ASSINATURA, xml,
                        "XML sem elemento assinável (infNFe/infEvento/infInut).");
            }
            infNFe.setIdAttribute("Id", true);
            String uri = "#" + infNFe.getAttribute("Id");

            XMLSignatureFactory fabrica = XMLSignatureFactory.getInstance("DOM");
            Reference referencia = fabrica.newReference(uri,
                    fabrica.newDigestMethod(DigestMethod.SHA1, null),
                    List.of(
                            fabrica.newTransform(Transform.ENVELOPED, (TransformParameterSpec) null),
                            fabrica.newTransform(CanonicalizationMethod.INCLUSIVE,
                                    (TransformParameterSpec) null)),
                    null, null);
            SignedInfo signedInfo = fabrica.newSignedInfo(
                    fabrica.newCanonicalizationMethod(CanonicalizationMethod.INCLUSIVE,
                            (C14NMethodParameterSpec) null),
                    fabrica.newSignatureMethod(SignatureMethod.RSA_SHA1, null),
                    List.of(referencia));

            KeyInfoFactory keyInfoFactory = fabrica.getKeyInfoFactory();
            X509Data x509Data = keyInfoFactory.newX509Data(List.of(certificado));
            KeyInfo keyInfo = keyInfoFactory.newKeyInfo(List.of(x509Data));

            XMLSignature assinatura = fabrica.newXMLSignature(signedInfo, keyInfo);
            Element pai = (Element) infNFe.getParentNode();
            DOMSignContext contexto = new DOMSignContext(chavePrivada, pai);
            assinatura.sign(contexto);

            return new Resultado(Status.ASSINADO, serializar(documento),
                    "Nota assinada com o certificado A1 da loja.");
        } catch (Exception e) {
            // Nunca logar senha/certificado; só o tipo do erro.
            log.warn("Falha ao assinar NFC-e da loja {}: {}", lojaId, e.getClass().getSimpleName());
            return new Resultado(Status.ERRO_ASSINATURA, xml,
                    "Não foi possível assinar a nota com o certificado da loja. "
                            + "Confira o certificado A1 e a senha configurados no servidor.");
        }
    }

    private KeyStore carregarCertificado(Long lojaId) throws Exception {
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        char[] senha = segredos.senhaCertificado(lojaId).toCharArray();
        byte[] base64 = segredos.certificadoBase64(lojaId);
        try (InputStream entrada = base64 != null
                ? new ByteArrayInputStream(base64)
                : new FileInputStream(segredos.caminhoCertificado(lojaId))) {
            keyStore.load(entrada, senha);
        }
        return keyStore;
    }

    private String primeiroAliasComChave(KeyStore keyStore) throws Exception {
        Enumeration<String> aliases = keyStore.aliases();
        while (aliases.hasMoreElements()) {
            String alias = aliases.nextElement();
            if (keyStore.isKeyEntry(alias)) return alias;
        }
        throw new IllegalStateException("Certificado sem chave privada.");
    }

    private Document parse(String xml) throws Exception {
        DocumentBuilderFactory fabrica = DocumentBuilderFactory.newInstance();
        fabrica.setNamespaceAware(true);
        // Proteção contra XXE: o XML é gerado por nós, mas não custa travar.
        fabrica.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return fabrica.newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }

    private String serializar(Document documento) throws Exception {
        StringWriter saida = new StringWriter();
        TransformerFactory.newInstance().newTransformer()
                .transform(new DOMSource(documento), new StreamResult(saida));
        return saida.toString();
    }
}
