package dev.ottamote.protocol

import android.content.Context
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

internal data class ClientIdentity(
    val privateKey: java.security.PrivateKey,
    val certificate: X509Certificate,
)

internal data class PairedTv(
    val fingerprint: String,
    val name: String,
    val hosts: Set<String>,
    val lastConnectedAt: Long,
    val certificate: X509Certificate,
)

/** Stores one client identity and any number of paired TVs, across any number of Wi-Fi networks. */
internal class ClientIdentityStore(context: Context) {
    private val preferences = EncryptedSharedPreferences.create(
        context,
        "ottamote_credentials",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    @Volatile private var migrated = false

    @Synchronized
    fun loadOrCreate(): ClientIdentity {
        val privateKeyData = preferences.getString(CLIENT_KEY, null)
        val certificateData = preferences.getString(CLIENT_CERT, null)
        if (privateKeyData != null && certificateData != null) {
            return decodeIdentity(privateKeyData, certificateData)
        }
        check(privateKeyData == null && certificateData == null) { "Stored client identity is incomplete" }
        val identity = createIdentity()
        preferences.edit()
            .putString(CLIENT_KEY, encode(identity.privateKey.encoded))
            .putString(CLIENT_CERT, encode(identity.certificate.encoded))
            .apply()
        return identity
    }

    @Synchronized
    fun pairedTvs(): List<PairedTv> {
        migrateLegacy()
        return preferences.all.keys
            .filter { it.startsWith(PAIRED_PREFIX) }
            .mapNotNull { key -> decodePairedTv(preferences.getString(key, null) ?: return@mapNotNull null) }
            .sortedByDescending { it.lastConnectedAt }
    }

    fun pairedTv(host: String): PairedTv? = pairedTvs().firstOrNull { host in it.hosts }

    fun findPairedTv(certificate: X509Certificate): PairedTv? {
        val fingerprint = fingerprint(certificate)
        return pairedTvs().firstOrNull { it.fingerprint == fingerprint }
    }

    @Synchronized
    fun savePairedTv(name: String, host: String, certificate: X509Certificate): PairedTv {
        migrateLegacy()
        val fingerprint = fingerprint(certificate)
        val existing = decodePairedTv(preferences.getString(PAIRED_PREFIX + fingerprint, null))
        val tv = PairedTv(
            fingerprint = fingerprint,
            name = name.ifBlank { existing?.name ?: "Android TV" },
            hosts = (existing?.hosts.orEmpty() + host),
            lastConnectedAt = System.currentTimeMillis(),
            certificate = certificate,
        )
        preferences.edit().putString(PAIRED_PREFIX + fingerprint, encodePairedTv(tv)).apply()
        return tv
    }

    @Synchronized
    fun forgetTv(fingerprint: String) {
        preferences.edit().remove(PAIRED_PREFIX + fingerprint).apply()
    }

    @Synchronized
    fun forgetAll() {
        migrateLegacy()
        val keys = preferences.all.keys.filter { it.startsWith(PAIRED_PREFIX) || it.startsWith(LEGACY_PREFIX) }
        preferences.edit().apply { keys.forEach { remove(it) } }.apply()
    }

    /** Old versions stored one certificate per host; convert those into the multi-TV store once. */
    private fun migrateLegacy() {
        if (migrated) return
        val legacy = preferences.all.filterKeys { it.startsWith(LEGACY_PREFIX) }
        for ((_, value) in legacy) {
            val certificate = (value as? String)?.let { decodeCertificate(Base64.decode(it, Base64.NO_WRAP)) }
                ?: continue
            val fingerprint = fingerprint(certificate)
            if (preferences.contains(PAIRED_PREFIX + fingerprint)) continue
            val tv = PairedTv(fingerprint, "Android TV", emptySet(), 0L, certificate)
            preferences.edit().putString(PAIRED_PREFIX + fingerprint, encodePairedTv(tv)).apply()
        }
        migrated = true
    }

    private fun encodePairedTv(tv: PairedTv): String = listOf(
        tv.name.replace('\n', ' '),
        tv.hosts.joinToString(","),
        tv.lastConnectedAt.toString(),
        encode(tv.certificate.encoded),
    ).joinToString("\n")

    private fun decodePairedTv(raw: String?): PairedTv? {
        if (raw == null) return null
        val parts = raw.split('\n')
        if (parts.size != 4) return null
        val certificate = decodeCertificate(Base64.decode(parts[3], Base64.NO_WRAP))
        return PairedTv(
            fingerprint = fingerprint(certificate),
            name = parts[0].ifBlank { "Android TV" },
            hosts = parts[1].split(',').filter { it.isNotBlank() }.toSet(),
            lastConnectedAt = parts[2].toLongOrNull() ?: 0L,
            certificate = certificate,
        )
    }

    private fun decodeIdentity(key: String, certificate: String): ClientIdentity = ClientIdentity(
        KeyFactory.getInstance("RSA").generatePrivate(
            PKCS8EncodedKeySpec(Base64.decode(key, Base64.NO_WRAP)),
        ),
        decodeCertificate(Base64.decode(certificate, Base64.NO_WRAP)),
    )

    private fun decodeCertificate(encoded: ByteArray): X509Certificate =
        CertificateFactory.getInstance("X.509").generateCertificate(encoded.inputStream()) as X509Certificate

    private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    internal fun fingerprint(certificate: X509Certificate): String =
        MessageDigest.getInstance("SHA-256").digest(certificate.encoded).joinToString("") { "%02x".format(it) }

    companion object {
        private const val CLIENT_KEY = "client_private_key"
        private const val CLIENT_CERT = "client_certificate"
        private const val PAIRED_PREFIX = "paired_tv_"
        private const val LEGACY_PREFIX = "tv_certificate_"

        private fun createIdentity(): ClientIdentity {
            val keyPair = KeyPairGenerator.getInstance("RSA").run {
                initialize(2048, SecureRandom())
                generateKeyPair()
            }
            val now = System.currentTimeMillis()
            val name = X500Name("CN=Ottamote")
            val builder = JcaX509v3CertificateBuilder(
                name,
                BigInteger(96, SecureRandom()),
                Date(now - 60_000),
                Date(now + 10L * 365 * 24 * 60 * 60 * 1000),
                name,
                keyPair.public,
            )
            val certificate = JcaX509CertificateConverter().getCertificate(
                builder.build(
                    JcaContentSignerBuilder("SHA256withRSA").build(keyPair.private),
                ),
            )
            certificate.checkValidity()
            certificate.verify(keyPair.public)
            return ClientIdentity(keyPair.private, certificate)
        }
    }
}

internal object TvTls {
    fun context(identity: ClientIdentity, pinnedPeer: X509Certificate? = null): SSLContext {
        val password = "ottamote-client".toCharArray()
        val keyStore = KeyStore.getInstance("PKCS12").apply {
            load(null, null)
            setKeyEntry("client", identity.privateKey, password, arrayOf(identity.certificate))
        }
        val keyManagerFactory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply {
            init(keyStore, password)
        }
        val trustManager = object : X509TrustManager {
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()

            override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) = Unit

            override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) {
                val peer = chain.firstOrNull() ?: throw CertificateException("TV sent no certificate")
                if (pinnedPeer != null && !MessageDigest.isEqual(peer.encoded, pinnedPeer.encoded)) {
                    throw CertificateException("TV certificate changed; pair with this TV again")
                }
            }
        }
        return SSLContext.getInstance("TLS").apply {
            init(keyManagerFactory.keyManagers, arrayOf<TrustManager>(trustManager), SecureRandom())
        }
    }
}
