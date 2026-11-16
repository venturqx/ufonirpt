package org.schabi.newpipe.tournesol

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.text.TextUtils
import android.util.Log
import io.reactivex.rxjava3.plugins.RxJavaPlugins
import io.reactivex.rxjava3.schedulers.Schedulers
import java.io.IOException
import okhttp3.FormBody
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyString
import org.mockito.MockedStatic
import org.mockito.Mockito

class TournesolAuthManagerStateTest {
    /** Answers token requests with the queued replies, in order. */
    private class FakeTokenServer : Interceptor {
        val replies = ArrayDeque<() -> Pair<Int, String>>()
        val forms = mutableListOf<Map<String, String>>()

        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val form = request.body as FormBody
            forms += (0 until form.size).associate { form.name(it) to form.value(it) }
            val (status, body) = replies.removeFirst()()
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(status)
                .message("")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private val prefs = InMemoryPrefs()
    private val server = FakeTokenServer()
    private val scoreBackend = FakeScoreBackend()
    private val context = Mockito.mock(Context::class.java)
    private var storageReadable = true

    private lateinit var logMock: MockedStatic<Log>
    private lateinit var uriMock: MockedStatic<Uri>
    private lateinit var textUtilsMock: MockedStatic<TextUtils>

    @Before
    fun setUp() {
        logMock = Mockito.mockStatic(Log::class.java)
        uriMock = Mockito.mockStatic(Uri::class.java)
        uriMock.`when`<Uri> { Uri.parse(anyString()) }.thenAnswer { Mockito.mock(Uri::class.java) }
        textUtilsMock = Mockito.mockStatic(TextUtils::class.java)
        textUtilsMock.`when`<Boolean> { TextUtils.isEmpty(any()) }.thenAnswer { invocation ->
            val cs = invocation.getArgument<CharSequence?>(0)
            cs == null || cs.isEmpty()
        }

        // The static mocks above only work on this thread, so run the io work here too.
        RxJavaPlugins.setIoSchedulerHandler { Schedulers.trampoline() }

        Mockito.`when`(context.applicationContext).thenReturn(context)
        val client = OkHttpClient.Builder().addInterceptor(server).build()
        TournesolHttpClient.provider = { client }
        setManagerField(
            "storage",
            TournesolAuthStorage(
                legacyPrefs = InMemoryPrefs(),
                openEncryptedPrefs = { if (storageReadable) prefs else throw IllegalStateException("unreadable") },
                wipeStorage = {}
            )
        )
        setManagerField("session", null)
        setSharedScoreStore(CompareScoreStore(scoreBackend))
    }

    @After
    fun tearDown() {
        TournesolHttpClient.provider = { null }
        setManagerField("storage", null)
        setManagerField("session", null)
        setSharedScoreStore(null)
        RxJavaPlugins.reset()
        logMock.close()
        uriMock.close()
        textUtilsMock.close()
    }

    private fun setManagerField(name: String, value: Any?) {
        TournesolAuthManager::class.java.getDeclaredField(name)
            .apply { isAccessible = true }
            .set(TournesolAuthManager, value)
    }

    private fun setSharedScoreStore(store: CompareScoreStore?) {
        CompareScoreStore::class.java.getDeclaredField("shared")
            .apply { isAccessible = true }
            .set(null, store)
    }

    private fun grant(access: String, refresh: String, expiresIn: Int = 3600): () -> Pair<Int, String> = {
        200 to """{"access_token":"$access","token_type":"Bearer","expires_in":$expiresIn,"refresh_token":"$refresh"}"""
    }

    private fun login() = TournesolAuthManager.login(context, "alice", "secret")
        .test()

    private fun validToken() = TournesolAuthManager.getValidAccessToken(context)
        .test()

    private fun loginWithExpiredToken() {
        server.replies += grant("access-1", "refresh-1", expiresIn = 0)
        login().assertComplete()
    }

    // Login

    @Test
    fun `login sends the credentials and stores the username and tokens`() {
        server.replies += grant("access-1", "refresh-1")

        login().assertComplete()

        assertEquals("password", server.forms.single()["grant_type"])
        assertEquals("alice", server.forms.single()["username"])
        assertEquals("secret", server.forms.single()["password"])
        assertEquals("alice", TournesolAuthManager.getUsername(context))
        validToken().assertResult("access-1")
        assertEquals("a still valid token must not be refreshed", 1, server.forms.size)
    }

    @Test
    fun `the password is never stored`() {
        server.replies += grant("access-1", "refresh-1")

        login().assertComplete()

        assertFalse(prefs.values.values.any { it.toString().contains("secret") })
    }

    @Test
    fun `rejected login stores nothing`() {
        server.replies += { 400 to """{"error":"invalid_grant"}""" }

        login().assertError { it is TokenEndpointException && it.isInvalidGrant }

        assertTrue(prefs.values.isEmpty())
        validToken().assertResult()
    }

    @Test
    fun `login fails when the tokens cannot be stored`() {
        storageReadable = false
        server.replies += grant("access-1", "refresh-1")

        login().assertError(IllegalStateException::class.java)
    }

    // Access token

    @Test
    fun `no token when never logged in`() {
        validToken().assertResult()

        assertTrue(server.forms.isEmpty())
    }

    @Test
    fun `no token when the storage is unreadable`() {
        storageReadable = false

        validToken().assertResult()
    }

    @Test
    fun `expired token is refreshed and the rotated refresh token is kept`() {
        loginWithExpiredToken()
        server.replies += grant("access-2", "refresh-2", expiresIn = 0)
        server.replies += grant("access-3", "refresh-3")

        validToken().assertResult("access-2")
        validToken().assertResult("access-3")

        assertEquals("refresh_token", server.forms[1]["grant_type"])
        assertEquals("refresh-1", server.forms[1]["refresh_token"])
        assertEquals("refresh-2", server.forms[2]["refresh_token"])
    }

    @Test
    fun `refreshed token is reused until it expires`() {
        loginWithExpiredToken()
        server.replies += grant("access-2", "refresh-2")

        validToken().assertResult("access-2")
        validToken().assertResult("access-2")

        assertEquals(2, server.forms.size)
    }

    @Test
    fun `rejected refresh token signs the user out`() {
        loginWithExpiredToken()
        val signedOut = TournesolAuthManager.signedOut().test()
        server.replies += { 400 to """{"error":"invalid_grant"}""" }

        validToken().assertError(SessionExpiredException::class.java)

        signedOut.assertValueCount(1)
        assertNull(TournesolAuthManager.getUsername(context))
        validToken().assertResult()
        assertEquals("a signed out user must not hit the server again", 2, server.forms.size)
    }

    @Test
    fun `network failure during refresh keeps the user logged in`() {
        loginWithExpiredToken()
        server.replies += { throw IOException("offline") }
        server.replies += grant("access-2", "refresh-2")

        validToken().assertError(IOException::class.java)
        validToken().assertResult("access-2")

        assertEquals("refresh-1", server.forms[2]["refresh_token"])
        assertEquals("alice", TournesolAuthManager.getUsername(context))
    }

    @Test
    fun `server error during refresh keeps the user logged in`() {
        loginWithExpiredToken()
        server.replies += { 503 to "unavailable" }
        server.replies += grant("access-2", "refresh-2")

        validToken().assertError(TokenEndpointException::class.java)
        validToken().assertResult("access-2")
    }

    // Profile

    @Test
    fun `username is trimmed to null when blank or missing`() {
        assertNull(TournesolAuthManager.getUsername(context))

        TournesolAuthManager.saveUsername(context, "  ")

        assertNull(TournesolAuthManager.getUsername(context))
    }

    @Test
    fun `comparison count is unknown until saved`() {
        assertNull(TournesolAuthManager.getComparisonCount(context))

        TournesolAuthManager.incrementComparisonCount(context)

        assertNull(TournesolAuthManager.getComparisonCount(context))
    }

    @Test
    fun `increment adds one to a known comparison count`() {
        TournesolAuthManager.saveComparisonCount(context, 41)

        TournesolAuthManager.incrementComparisonCount(context)

        assertEquals(41 + 1, TournesolAuthManager.getComparisonCount(context))
    }

    @Test
    fun `profile counts the comparisons made since it was first loaded today`() {
        TournesolAuthManager.saveUsername(context, "alice")
        TournesolAuthManager.saveComparisonCount(context, 10)

        val first = TournesolAuthManager.loadProfile(context).blockingGet()
        TournesolAuthManager.incrementComparisonCount(context)
        TournesolAuthManager.incrementComparisonCount(context)
        val second = TournesolAuthManager.loadProfile(context).blockingGet()

        assertEquals(TournesolProfile("alice", 10, 0), first)
        assertEquals(TournesolProfile("alice", 12, 2), second)
    }

    @Test
    fun `profile is empty when logged out`() {
        assertEquals(TournesolProfile(null, null, 0), TournesolAuthManager.loadProfile(context).blockingGet())
    }

    // Sign out

    @Test
    fun `sign out forgets tokens, profile and local comparison scores`() {
        server.replies += grant("access-1", "refresh-1")
        login().assertComplete()
        TournesolAuthManager.saveComparisonCount(context, 10)
        TournesolAuthManager.loadProfile(context).blockingGet()
        scoreBackend.submitted = setOf("yt:a|yt:b")
        scoreBackend.scores = "{}"
        val signedOut = TournesolAuthManager.signedOut().test()

        TournesolAuthManager.clearAuthState(context)

        signedOut.assertValueCount(1)
        assertTrue(prefs.values.isEmpty())
        assertTrue(scoreBackend.submitted.isEmpty())
        validToken().assertResult()
    }
}

private class FakeScoreBackend : CompareScoreBackend {
    var submitted = emptySet<String>()
    var scores: String? = null

    override fun readSubmitted() = submitted

    override fun writeSubmitted(pairs: Set<String>) {
        submitted = pairs
    }

    override fun readScores() = scores

    override fun writeScores(json: String) {
        scores = json
    }
}

private class InMemoryPrefs : SharedPreferences by Mockito.mock(SharedPreferences::class.java) {
    val values = mutableMapOf<String, Any>()

    override fun contains(key: String): Boolean = key in values

    override fun getString(key: String, defValue: String?): String? = values[key] as String? ?: defValue

    override fun getInt(key: String, defValue: Int): Int = values[key] as Int? ?: defValue

    override fun edit(): SharedPreferences.Editor = Editor()

    private inner class Editor : SharedPreferences.Editor by Mockito.mock(SharedPreferences.Editor::class.java) {
        private val pending = mutableMapOf<String, Any?>()

        override fun putString(key: String, value: String?) = also { pending[key] = value }

        override fun putInt(key: String, value: Int) = also { pending[key] = value }

        override fun remove(key: String) = also { pending[key] = null }

        override fun commit(): Boolean {
            apply()
            return true
        }

        override fun apply() {
            pending.forEach { (key, value) ->
                if (value == null) values.remove(key) else values[key] = value
            }
        }
    }
}
