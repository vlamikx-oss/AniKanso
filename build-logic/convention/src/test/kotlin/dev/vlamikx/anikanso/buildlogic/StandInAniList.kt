// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.sun.net.httpserver.HttpServer
import org.junit.rules.ExternalResource
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/** A local server that answers as AniList would, for the tests of the checks that ask it. */
class StandInAniList : ExternalResource() {
    data class Answer(val status: Int, val body: String, val retryAfter: String = "0")

    private val testIsOver = CountDownLatch(1)
    private val executor = Executors.newCachedThreadPool()
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    private val count = AtomicInteger()

    @Volatile
    private var answers: List<Answer?> = emptyList()

    val url = "http://${server.address.hostString}:${server.address.port}"

    /** How many requests came since the last [answer]. */
    val requests get() = count.get()

    /** Gives each request the next of [answers], and the last one from then on. Null leaves a request waiting. */
    fun answer(vararg answers: Answer?) {
        this.answers = answers.toList()
        count.set(0)
    }

    fun answer(status: Int, body: String) = answer(Answer(status, body))

    /** Refuses every connection from now on. */
    fun stop() = server.stop(0)

    override fun before() {
        server.executor = executor
        server.createContext("/") { exchange ->
            val index = count.getAndIncrement()
            when (val now = answers[index.coerceAtMost(answers.lastIndex)]) {
                null -> testIsOver.await()

                else -> {
                    val body = now.body.toByteArray()
                    exchange.responseHeaders["Retry-After"] = now.retryAfter
                    exchange.sendResponseHeaders(now.status, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
            }
        }
        server.start()
    }

    override fun after() {
        testIsOver.countDown()
        server.stop(0)
        executor.shutdownNow()
    }
}
