package org.schabi.newpipe.tournesol

import android.net.Uri
import android.text.TextUtils
import android.util.Log
import okhttp3.Credentials
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyString
import org.mockito.MockedStatic
import org.mockito.Mockito

class TournesolTokenFallbackTest {
    private class FakeTournesol(
        private val pages: Map<String, String>,
        private val tokenReply: (authorization: String?) -> Pair<Int, String>
    ) : Interceptor {
        val requested = mutableListOf<String>()
        val tokenAuthorizations = mutableListOf<String?>()

        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val url = request.url.toString()
            requested += url
            val (status, body) = if (url == TOKEN_URL) {
                val authorization = request.header("Authorization")
                tokenAuthorizations += authorization
                tokenReply(authorization)
            } else {
                pages[url]?.let { 200 to it } ?: (404 to "")
            }
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(status)
                .message("")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private lateinit var logMock: MockedStatic<Log>
    private lateinit var uriMock: MockedStatic<Uri>
    private lateinit var textUtilsMock: MockedStatic<TextUtils>

    @Before
    fun setUp() {
        logMock = Mockito.mockStatic(Log::class.java)
        logMock.`when`<Int> { Log.w(anyString(), anyString(), any()) }.thenReturn(0)

        uriMock = Mockito.mockStatic(Uri::class.java)
        uriMock.`when`<Uri> { Uri.parse(anyString()) }.thenAnswer { Mockito.mock(Uri::class.java) }

        textUtilsMock = Mockito.mockStatic(TextUtils::class.java)
        textUtilsMock.`when`<Boolean> { TextUtils.isEmpty(any()) }.thenAnswer { invocation ->
            val cs = invocation.getArgument<CharSequence?>(0)
            cs == null || cs.isEmpty()
        }

        resetSharedSecretState()
    }

    @After
    fun tearDown() {
        TournesolHttpClient.provider = { null }
        resetSharedSecretState()
        logMock.close()
        uriMock.close()
        textUtilsMock.close()
    }

    private fun resetSharedSecretState() {
        val state = TournesolSecretExtractor::class.java.getDeclaredField("SHARED_STATE")
            .apply { isAccessible = true }
            .get(null)
        listOf("secrets", "lastScanMillis").forEach { name ->
            state.javaClass.getDeclaredField(name).apply { isAccessible = true }.set(state, null)
        }
    }

    private fun serve(server: FakeTournesol) {
        val client = OkHttpClient.Builder().addInterceptor(server).build()
        TournesolHttpClient.provider = { client }
    }

    private fun acceptOnly(authorization: String): (String?) -> Pair<Int, String> = { presented ->
        if (presented == authorization) 200 to GRANT else 401 to INVALID_CLIENT
    }

    @Test
    fun `rotated client secret is rescanned and the request retried with it`() {
        val server = FakeTournesol(SITE_WITH_ROTATED_SECRETS, acceptOnly(ROTATED_AUTHORIZATION))
        serve(server)

        val response = TournesolAuthManager.performTokenRefresh("old-refresh").test()
            .assertNoErrors()
            .values()
            .single()

        assertEquals("new-access", response.accessToken)
        assertEquals("new-refresh", response.refreshToken)
        assertEquals(listOf(TOKEN_URL, HOME_URL, BUNDLE_URL, TOKEN_URL), server.requested)
        assertNotEquals(ROTATED_AUTHORIZATION, server.tokenAuthorizations[0])
        assertEquals(ROTATED_AUTHORIZATION, server.tokenAuthorizations[1])
    }

    @Test
    fun `rescanned secrets are used first by the next request`() {
        val server = FakeTournesol(SITE_WITH_ROTATED_SECRETS, acceptOnly(ROTATED_AUTHORIZATION))
        serve(server)
        TournesolAuthManager.performTokenRefresh("old-refresh").test().assertNoErrors()
        server.requested.clear()

        TournesolAuthManager.performPasswordLogin("user", "password").test().assertNoErrors()

        assertEquals(listOf(TOKEN_URL), server.requested)
    }

    @Test
    fun `password login also recovers from a rotated client secret`() {
        val server = FakeTournesol(SITE_WITH_ROTATED_SECRETS, acceptOnly(ROTATED_AUTHORIZATION))
        serve(server)

        val response = TournesolAuthManager.performPasswordLogin("user", "password").test()
            .assertNoErrors()
            .values()
            .single()

        assertEquals("new-access", response.accessToken)
        assertEquals(ROTATED_AUTHORIZATION, server.tokenAuthorizations.last())
    }

    @Test
    fun `invalid_grant fails without rescanning or retrying`() {
        val server = FakeTournesol(SITE_WITH_ROTATED_SECRETS) { 400 to """{"error":"invalid_grant"}""" }
        serve(server)

        TournesolAuthManager.performTokenRefresh("old-refresh").test()
            .assertNoValues()
            .assertError { it is TokenEndpointException && it.isInvalidGrant }

        assertEquals(listOf(TOKEN_URL), server.requested)
    }

    @Test
    fun `server error fails without rescanning or retrying`() {
        val server = FakeTournesol(SITE_WITH_ROTATED_SECRETS) { 503 to "unavailable" }
        serve(server)

        TournesolAuthManager.performTokenRefresh("old-refresh").test()
            .assertError(TokenEndpointException::class.java)

        assertEquals(listOf(TOKEN_URL), server.requested)
    }

    @Test
    fun `still rejected after the rescan surfaces invalid_client after one retry`() {
        val server = FakeTournesol(SITE_WITH_ROTATED_SECRETS) { 401 to INVALID_CLIENT }
        serve(server)

        TournesolAuthManager.performTokenRefresh("old-refresh").test()
            .assertNoValues()
            .assertError { it is TokenEndpointException && it.isInvalidClient }

        assertEquals(listOf(TOKEN_URL, HOME_URL, BUNDLE_URL, TOKEN_URL), server.requested)
    }

    @Test
    fun `rescanned secrets the server rejects are not used by the next request`() {
        val server = FakeTournesol(SITE_WITH_ROTATED_SECRETS) { 401 to INVALID_CLIENT }
        serve(server)
        TournesolAuthManager.performTokenRefresh("old-refresh").test()
        val builtInAuthorization = server.tokenAuthorizations[0]
        server.tokenAuthorizations.clear()

        TournesolAuthManager.performTokenRefresh("old-refresh").test()

        assertEquals(builtInAuthorization, server.tokenAuthorizations[0])
    }

    @Test
    fun `failed rescan retries once with the built-in secrets`() {
        val server = FakeTournesol(emptyMap()) { 401 to INVALID_CLIENT }
        serve(server)

        TournesolAuthManager.performTokenRefresh("old-refresh").test()
            .assertNoValues()
            .assertError { it is TokenEndpointException && it.isInvalidClient }

        assertEquals(listOf(TOKEN_URL, HOME_URL, TOKEN_URL), server.requested)
        assertEquals(server.tokenAuthorizations[0], server.tokenAuthorizations[1])
    }

    private companion object {
        const val TOKEN_URL = "https://api.tournesol.app/o/token/"
        const val HOME_URL = "https://tournesol.app/"
        const val BUNDLE_URL = "https://tournesol.app/assets/main-abc.js"
        const val INVALID_CLIENT = """{"error":"invalid_client"}"""
        const val GRANT =
            """{"access_token":"new-access","token_type":"Bearer","expires_in":3600,"refresh_token":"new-refresh"}"""
        val ROTATED_ID = "a".repeat(40)
        val ROTATED_SECRET = "b".repeat(128)
        val ROTATED_AUTHORIZATION = Credentials.basic(ROTATED_ID, ROTATED_SECRET, Charsets.UTF_8)
        val SITE_WITH_ROTATED_SECRETS = mapOf(
            HOME_URL to "<script src=\"/assets/main-abc.js\"></script>",
            BUNDLE_URL to "client_id:\"$ROTATED_ID\",client_secret:\"$ROTATED_SECRET\""
        )
    }
}
