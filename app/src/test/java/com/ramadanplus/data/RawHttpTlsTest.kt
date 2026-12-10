package com.ramadanplus.data

import com.ramadanplus.data.net.HttpRequest
import com.ramadanplus.data.net.rawExchange
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyFactory
import java.security.KeyStore
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket

/**
 * A real TLS handshake against a real certificate that the platform does not trust.
 *
 * This is the runtime counterpart to reading RawHttp for a trust-all manager. If a custom trust
 * manager or a permissive HostnameVerifier were ever added there, this handshake would start
 * succeeding instead of failing, which is the regression worth catching.
 *
 * The server presents a self-signed certificate that nothing trusts, so a correct client must fail
 * the handshake rather than complete the exchange. The certificate and key are test-only and are
 * generated for this purpose; they are worthless outside this test.
 */
class RawHttpTlsTest {

    private val certificatePem = """
-----BEGIN CERTIFICATE-----
MIICzjCCAbagAwIBAgIJALb2AW5+bQcvMA0GCSqGSIb3DQEBCwUAMBQxEjAQBgNV
BAMTCWxvY2FsaG9zdDAgFw0yNjEyMTAyMjAyMjdaGA8yMTI2MTExNjIyMDIyN1ow
FDESMBAGA1UEAxMJbG9jYWxob3N0MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIB
CgKCAQEA66ilbP4cH49aAOaxIv9tNVjpPvXrUUSguDON995hseCdqVlCRGHumQKk
LBNzQkhjzUMqo1B6KBNccg73DZQiKG75JRQYAHFo9fkNP8PfL7zbQvsnxWP710PV
g4OPGnUlN0CIP2extoLPR+euG87zzknGvxaL054iaj/nPZtcIZHaF2Mf9C++tjGZ
TxPAb4bCQTmr0Kk1gwHZRCsPGsCjd15yHElCIVzmlnNJ87vP2dACDV4CWxFV+afH
aurBGEwU+JUM7DgSMo7Nw0jHp94Lf8ZyrFpM5VdxapbAlsmpAtGv1CZ5LDwQ76Ip
Ip2VXFWa/sHBPsKQmRA1GifwYhZJswIDAQABoyEwHzAdBgNVHQ4EFgQUzGds9v20
BmWsK57r8v3pxfqIqUAwDQYJKoZIhvcNAQELBQADggEBAOYohUaTYOOJIa8kATqk
MErhzIOWyg1l/s8s7N2hAoecek4Fll/kw7r9ZYE3jcjFlHMYK1TR8bYfXG0sm4qy
wodRFBm12sVV19g8bnqWFT+iunNhXqY+67ZXaN4Ic+BraQOS6JGYlgWGKFUWZRCx
gFB+/JKNg6oVt5C32v6KyLJhoiywm6DCikr4VgQhkGNOJ2MGgNS0epXZFEMrZhiF
VWhawlDq1RccNZbJ90jGbVBmDf3MwDEvTD32VScdPDi5VkKPNlHbiyZP/dV9LD8c
AtfiK3In+YcKIe9j3V2AoxwVE/wCtnZhSCnmtp8xmICs2sP6FT3Xdeu4BvHvPBpz
bBg=
-----END CERTIFICATE-----
""".trimIndent()

    private val privateKeyPem = """
-----BEGIN PRIVATE KEY-----
MIIEvQIBADANBgkqhkiG9w0BAQEFAASCBKcwggSjAgEAAoIBAQDrqKVs/hwfj1oA
5rEi/201WOk+9etRRKC4M4333mGx4J2pWUJEYe6ZAqQsE3NCSGPNQyqjUHooE1xy
DvcNlCIobvklFBgAcWj1+Q0/w98vvNtC+yfFY/vXQ9WDg48adSU3QIg/Z7G2gs9H
564bzvPOSca/FovTniJqP+c9m1whkdoXYx/0L762MZlPE8BvhsJBOavQqTWDAdlE
Kw8awKN3XnIcSUIhXOaWc0nzu8/Z0AINXgJbEVX5p8dq6sEYTBT4lQzsOBIyjs3D
SMen3gt/xnKsWkzlV3FqlsCWyakC0a/UJnksPBDvoikinZVcVZr+wcE+wpCZEDUa
J/BiFkmzAgMBAAECggEAPekxCKjbt5jgIuN4fwLO7Jh+sqlF2LRoauw0bH2yedpS
YVbPV4rI9c7hVakIe03sVlVCguRWK2gmvdpbomgb7zZ0Yv7b7WXeFt0G041Aediq
W/cCtFN3qs6p7eKmumMzU0gzY0D5ScMk9LWTor+kgroUKkiglIhzbyl5tVA3DKQ1
L7qpJRqHlAoTwjyi3DP757qcdBr5E5B3OkeFrO6bokd6eORJI/Q4MWeF2dohOshD
XESDJNGZQA9G1wzBGqASB/mNYFQqJBOByz09j5ShMa74Tl3/83LsSZOeJjp+SifJ
u9nwAUbLhFvoUxmkYsnL574/uYEzc2rfboAm+Q1XcQKBgQD438qfHaW07PxH+UjV
rtQreXAnDOTPv2VxwjJ/IfTDVwS3Y/2HywUq0GkukA+zavmrqU8euBQztskwsOPW
0/Oud5dp1S0z/wQQ9x+Rbtq4ZpA/OaXG+dw4fS4SYH/ZDOvmoDKLGVuYGxTikkkn
noDgJmHbap8qIOEX4yzDW+eUQwKBgQDyZ/ziDWql3jU1jlExnmuenO2f0J1fR+Vt
VSGIkWdGC3ksNrwHpoBaMG2xalGghPghtBrpamcb1AQrrszBGuWCKo0L/0RXzPBj
eIRnY2w9oYoW+D4t5B+N0dJXP3mZiCa/nFIFQ/u8k6TmK6t/1m+PovEoLvTt3HIR
08qhXERV0QKBgAQjpLkUwybJMkD4Mm/rYnf+oxDjNAMIieVkd3aJ2ApPrjJmpVbW
15UotjciCkDPrKtgO4KlSSC7D4mRx5hRGiJytr/53bCZszWdBpdiopyiiA+lI861
ZSZDXrrLhBTWFC5Xx79sgot7F9PU3wabqkUQHlyJ32/R8Cx3iM0PAEEFAoGAIvfZ
RQrGbbMGXflvwQanY7Qjm0BO02XdtM3pDnhbO4GAM16Z9UiRj3EZAdTifZNw7/u5
Ph65TQxipaKLqvekUAivXCGwzDGmI9NI1llDTgi1kOayoZAc9Sple2yOsBUx8cYt
FtFdyTBLQ2DdVo2qfj/1JeTQNFfupJ+2xVw4B2ECgYEAyssuXmqeSG4JrIB2XkHM
J0Z2Bn16Vmc3XHRKQpZ88FFPZTDus7NivmhP/coLKRWZaHOhgC/9zJLXvcK0/MvV
S1VBrfB8NrUulC42rQ+HQX12sOFh3p/6PApWqoQmOnWMn0cd8d7+8Yu3BZsc+9Rt
+ixW9oXcbeUyRkmqyDUKuJs=
-----END PRIVATE KEY-----
""".trimIndent()

    private fun pemBody(pem: String): ByteArray =
        Base64.getMimeDecoder().decode(
            pem.lineSequence()
                .filterNot { it.startsWith("-----") || it.isBlank() }
                .joinToString(""),
        )

    private fun serverContext(): SSLContext {
        val certificate = CertificateFactory.getInstance("X.509")
            .generateCertificate(pemBody(certificatePem).inputStream()) as X509Certificate
        val privateKey = KeyFactory.getInstance("RSA")
            .generatePrivate(PKCS8EncodedKeySpec(pemBody(privateKeyPem)))

        val store = KeyStore.getInstance("PKCS12")
        store.load(null, null)
        store.setKeyEntry("test", privateKey, "rawhttptest".toCharArray(), arrayOf(certificate))

        val keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            .apply { init(store, "rawhttptest".toCharArray()) }

        return SSLContext.getInstance("TLS").apply { init(keyManagers.keyManagers, null, null) }
    }

    @Test
    fun `an untrusted certificate fails the handshake instead of being accepted`() {
        val server = serverContext().serverSocketFactory.createServerSocket(0) as SSLServerSocket
        val port = server.localPort
        val acceptor = Thread {
            runCatching {
                server.accept().use { socket -> socket.getInputStream().read(ByteArray(16)) }
            }
        }.apply {
            isDaemon = true
            start()
        }

        val result = try {
            rawExchange(
                HttpRequest(
                    method = "PATCH",
                    url = "https://127.0.0.1:$port/v1/groups/grp_1",
                    headers = mapOf("Authorization" to "Bearer at-1"),
                    body = """{"name":"x"}""",
                ),
                connectTimeoutMillis = 5_000,
                readTimeoutMillis = 5_000,
            )
        } finally {
            runCatching { server.close() }
            acceptor.interrupt()
        }

        val failure = result as? DataResult.Failure
            ?: error("the handshake to an untrusted certificate succeeded; the client is not verifying it")
        val transport = failure.error as? DataError.Transport
            ?: error("expected a transport error, got ${failure.error}")
        val described = "${transport.reason} ${transport.cause.orEmpty()}".lowercase()
        assertTrue(
            "expected a certificate or handshake failure, got: $described",
            described.contains("cert") ||
                described.contains("handshake") ||
                described.contains("ssl") ||
                described.contains("trust"),
        )
    }
}
