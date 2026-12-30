package com.a2.mikhmon.net

import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Just enough FTP to put the hotspot pages on the router. RouterOS 6.49 has an
 * FTP server on port 21, and the binary API cannot write files, so this is the
 * way in from the phone. Same router user and password as the API login.
 */
class FtpUpload(
    private val host: String,
    private val user: String,
    private val pass: String,
    private val port: Int = 21
) {

    private lateinit var sock: Socket
    private lateinit var out: BufferedOutputStream
    private lateinit var reader: BufferedReader

    fun connect() {
        sock = Socket()
        sock.connect(InetSocketAddress(host, port), 8000)
        sock.soTimeout = 15000
        out = BufferedOutputStream(sock.getOutputStream())
        reader = BufferedReader(InputStreamReader(sock.getInputStream(), "UTF-8"))
        expect(readReply(), "220")
        val u = cmd("USER $user")
        if (!u.startsWith("230")) {
            val p = cmd("PASS $pass")
            if (!p.startsWith("230")) throw java.io.IOException("FTP: $p")
        }
        cmd("TYPE I")
    }

    private fun readReply(): String {
        val first = reader.readLine() ?: throw java.io.IOException("FTP: اتصال مقفول")
        if (first.length > 3 && first[3] == '-') {
            val code = first.substring(0, 3) + " "
            while (true) {
                val line = reader.readLine() ?: break
                if (line.startsWith(code)) return line
            }
        }
        return first
    }

    private fun expect(reply: String, code: String) {
        if (!reply.startsWith(code)) throw java.io.IOException("FTP: $reply")
    }

    private fun cmd(line: String): String {
        out.write((line + "\r\n").toByteArray(Charsets.UTF_8))
        out.flush()
        return readReply()
    }

    private fun passive(): Socket {
        val r = cmd("PASV")
        val open = r.indexOf('(')
        val close = r.indexOf(')', open + 1)
        if (open < 0 || close < 0) throw java.io.IOException("FTP: $r")
        val parts = r.substring(open + 1, close).split(",")
        if (parts.size < 6) throw java.io.IOException("FTP: $r")
        val ip = parts[0] + "." + parts[1] + "." + parts[2] + "." + parts[3]
        val p = parts[4].trim().toInt() * 256 + parts[5].trim().toInt()
        val d = Socket()
        d.connect(InetSocketAddress(ip, p), 8000)
        d.soTimeout = 15000
        return d
    }

    /** Writes one file; makes the folder first if the router says it is missing. */
    fun put(path: String, bytes: ByteArray) {
        var data = passive()
        var r = cmd("STOR $path")
        if (!r.startsWith("150") && !r.startsWith("125")) {
            data.close()
            if (r.startsWith("550")) {
                val dir = path.substringBeforeLast('/', "")
                if (dir.isNotEmpty()) {
                    cmd("MKD $dir")
                    data = passive()
                    r = cmd("STOR $path")
                }
            }
        }
        if (!r.startsWith("150") && !r.startsWith("125")) throw java.io.IOException("FTP: $r")
        val ds = data.getOutputStream()
        ds.write(bytes)
        ds.flush()
        ds.close()
        data.close()
        val done = readReply()
        if (!done.startsWith("226") && !done.startsWith("250")) throw java.io.IOException("FTP: $done")
    }

    fun close() {
        try {
            cmd("QUIT")
        } catch (e: Exception) {
        }
        try {
            sock.close()
        } catch (e: Exception) {
        }
    }
}
