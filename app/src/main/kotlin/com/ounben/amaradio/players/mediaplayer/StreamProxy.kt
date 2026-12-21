package com.ounben.amaradio.players.mediaplayer

import android.util.Log
import com.ounben.amaradio.Utils
import com.ounben.amaradio.station.live.ShoutcastInfo
import com.ounben.amaradio.station.live.StreamLiveInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.Arrays
import java.util.Locale
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class StreamProxy(private val httpClient: OkHttpClient, private val uri: String, private val callback: StreamProxyListener) {
    private val tag = "PROXY"
    private val readBuffer = ByteArray(256 * 16)
    private val sessionToken = UUID.randomUUID().toString()
    @Volatile
    private var localAddress: String? = null
    @Volatile
    private var isStopped = false
    @Volatile
    private var serverSocket: ServerSocket? = null
    @Volatile
    private var clientSocket: Socket? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    init {
        createProxy()
    }

    private fun createProxy() {
        if (Utils.isDebug) Log.d(tag, "thread started")
        scope.launch {
            try {
                connectToStream()
                if (Utils.isDebug) Log.d(tag, "createProxy() ended")
            } catch (e: Exception) {
                Log.e(tag, "", e)
            }
        }
    }

    private fun proxyDefaultStream(info: ShoutcastInfo?, inputStream: InputStream, outStream: OutputStream) {
        var bytesUntilMetaData = 0
        var streamHasMetaData = false
        if (info != null) {
            callback.onFoundShoutcastStream(info, isHls = false)
            bytesUntilMetaData = info.metadataOffset
            streamHasMetaData = true
        }
        while (!isStopped) {
            if (!streamHasMetaData || (bytesUntilMetaData > 0)) {
                var bytesToRead = readBuffer.size
                if (streamHasMetaData) {
                    bytesToRead = kotlin.math.min(bytesUntilMetaData, bytesToRead)
                }
                val readBytes = inputStream.read(readBuffer, 0, bytesToRead)
                if (readBytes <= 0) break
                if (streamHasMetaData) {
                    bytesUntilMetaData -= readBytes
                }
                outStream.write(readBuffer, 0, readBytes)
                callback.onBytesRead(readBuffer, 0, readBytes)
            } else {
                readMetaData(inputStream)
                bytesUntilMetaData = info!!.metadataOffset
            }
        }
    }

    private fun readMetaData(inputStream: InputStream): Int {
        val metadataBytes = inputStream.read() * 16
        var metadataBytesToRead = metadataBytes
        var readBytesBufferMetadata = 0
        if (Utils.isDebug) Log.d(tag, "metadata size:$metadataBytes")
        if (metadataBytes > 0) {
            Arrays.fill(readBuffer, 0.toByte())
            while (true) {
                val readBytes = inputStream.read(readBuffer, readBytesBufferMetadata, metadataBytesToRead)
                if (readBytes <= 0) break
                metadataBytesToRead -= readBytes
                readBytesBufferMetadata += readBytes
                if (metadataBytesToRead <= 0) {
                    val s = String(readBuffer, 0, metadataBytes, charset("utf-8"))
                    if (Utils.isDebug) Log.d(tag, "METADATA:$s")
                    val rawMetadata = decodeShoutcastMetadata(s)
                    val streamLiveInfo = StreamLiveInfo(rawMetadata)
                    if (Utils.isDebug) Log.d(tag, "META:${streamLiveInfo.title}")
                    callback.onFoundLiveStreamInfo(streamLiveInfo)
                    break
                }
            }
        }
        return readBytesBufferMetadata + 1
    }

    private suspend fun connectToStream() {
        isStopped = false
        var retry = MAX_RETRIES
        var socketProxy: Socket? = null
        var outputStream: OutputStream? = null
        var proxyServer: ServerSocket? = null
        try {
            if (Utils.isDebug) Log.d(tag, "creating local proxy")
            try {
                proxyServer = withContext(Dispatchers.IO) {
                    ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
                }
                serverSocket = proxyServer
            } catch (_: IOException) {
                return
            }
            val port = proxyServer.localPort
            localAddress = String.format(Locale.US, "http://127.0.0.1:%d/%s", port, sessionToken)
            val request = Request.Builder().url(uri)
                .addHeader("Icy-MetaData", "1")
                .build()
            while (!isStopped && (retry > 0)) {
                val currentResponse = withContext(Dispatchers.IO) {
                    try {
                        httpClient.newCall(request).execute()
                    } catch (_: IOException) {
                        null
                    }
                }

                currentResponse?.use { response ->
                    val responseBody = response.body
                    val contentType = responseBody.contentType()
                    if (Utils.isDebug) Log.d(tag, "waiting...")
                    
                    if (isStopped) return@use
                    
                    socketProxy?.close()
                    outputStream?.close()
                    callback.onStreamCreated(localAddress!!)
                    proxyServer.soTimeout = 5000
                    val accepted = withContext(Dispatchers.IO) {
                        try {
                            proxyServer.accept()
                        } catch (_: SocketTimeoutException) {
                            null
                        }
                    } ?: return@use
                    socketProxy = accepted
                    clientSocket = accepted
                    if (accepted.inetAddress?.isLoopbackAddress != true || !isAuthorizedRequest(accepted)) {
                        Log.w(tag, "Rejected unauthorized connection to StreamProxy")
                        accepted.close()
                        return@use
                    }
                    if (Utils.isDebug) Log.d(tag, "sending OK to the local media player")
                    val out = accepted.getOutputStream()
                    outputStream = out
                    out.write(
                        ("HTTP/1.0 200 OK\r\n" +
                                "Pragma: no-cache\r\n" +
                                "Content-Type: $contentType\r\n\r\n").toByteArray(charset("utf-8")),
                    )
                    val type = contentType.toString().lowercase(Locale.ROOT)
                    if (Utils.isDebug) Log.d(tag, "Content Type: $type")
                    if (type == "application/vnd.apple.mpegurl" || type == "application/x-mpegurl") {
                        Log.e(tag, "Cannot play HLS streams through proxy!")
                    } else {
                        val info = ShoutcastInfo.Decode(response)
                        proxyDefaultStream(info, responseBody.byteStream(), out)
                    }
                    retry = MAX_RETRIES
                } ?: run {
                    retry--
                }
                
                if (isStopped) break
                delay(1.seconds)
            }
        } catch (e: Exception) {
            Log.e(tag, "exception occurred inside the connection loop, retry. $e")
        } finally {
            serverSocket = null
            clientSocket = null
            withContext(Dispatchers.IO) {
                try {
                    proxyServer?.close()
                    socketProxy?.close()
                    outputStream?.close()
                } catch (e: IOException) {
                    Log.e(tag, "exception occurred while closing resources. $e")
                }
            }
        }
        if (!isStopped) {
            callback.onStreamStopped()
        }
        stop()
    }

    private fun decodeShoutcastMetadata(metadataStr: String): Map<String, String> {
        val metadata = HashMap<String, String>()
        val kvs = metadataStr.split(";").toTypedArray()
        for (kv in kvs) {
            val n = kv.indexOf('=')
            if (n < 1) continue
            val isString = n + 1 < kv.length && kv[kv.length - 1] == '\'' && kv[n + 1] == '\''
            val key = kv.substring(0, n)
            val `val` = if (isString) kv.substring(n + 2, kv.length - 1) else if (n + 1 < kv.length) kv.substring(n + 1) else ""
            metadata[key] = `val`
        }
        return metadata
    }

    private fun isAuthorizedRequest(socket: Socket): Boolean {
        return try {
            socket.soTimeout = 2000
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.ISO_8859_1))
            val requestLine = reader.readLine() ?: return false
            val expectedPath = "/$sessionToken"
            val parts = requestLine.split(" ")
            val pathMatches = parts.size >= 2 && parts[1] == expectedPath
            if (pathMatches) {
                while (true) {
                    val headerLine = reader.readLine()
                    if (headerLine.isNullOrEmpty()) break
                }
            }
            socket.soTimeout = 0
            pathMatches
        } catch (_: Exception) {
            false
        }
    }

    fun stop() {
        if (Utils.isDebug) Log.d(tag, "stopping proxy.")
        isStopped = true
        try {
            clientSocket?.close()
        } catch (_: Exception) {}
        try {
            serverSocket?.close()
        } catch (_: Exception) {}
        clientSocket = null
        serverSocket = null
        scope.cancel()
    }

    companion object {
        private const val MAX_RETRIES = 10
    }
}
