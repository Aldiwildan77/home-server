package dev.homeserver.tvpower

import android.security.keystore.KeyProperties
import android.security.keystore.KeyProtection
import android.util.Base64
import java.security.KeyFactory
import java.security.KeyStore
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory

object ClientTls {
    private const val ALIAS = "client"

    private fun decode(text: String): ByteArray = Base64.decode(text, Base64.DEFAULT)

    private fun certificate(text: String): Certificate =
        CertificateFactory.getInstance("X.509").generateCertificate(decode(text).inputStream())

    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    fun saveIdentity(key: String, cert: String) {
        val privateKey = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(decode(key)))
        val usage = KeyProtection.Builder(KeyProperties.PURPOSE_SIGN)
            .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256)
            .build()
        keyStore().setEntry(ALIAS, KeyStore.PrivateKeyEntry(privateKey, arrayOf(certificate(cert))), usage)
    }

    fun socketFactory(ca: String): SSLSocketFactory {
        val keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            .apply { init(keyStore(), null) }
        val trusted = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null)
            setCertificateEntry("ca", certificate(ca))
        }
        val trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            .apply { init(trusted) }
        return SSLContext.getInstance("TLS")
            .apply { init(keys.keyManagers, trust.trustManagers, null) }.socketFactory
    }
}
