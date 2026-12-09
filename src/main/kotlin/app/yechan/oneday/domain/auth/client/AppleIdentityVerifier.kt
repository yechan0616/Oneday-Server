package app.yechan.oneday.domain.auth.client

fun interface AppleIdentityVerifier {
    fun verify(
        identityToken: String,
        rawNonce: String,
    ): String
}
