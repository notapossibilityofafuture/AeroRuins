package com.example.aeroruins

import java.io.DataInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream

internal object SchematicNbt {
    fun read(input: InputStream): Map<String, Any> {
        DataInputStream(GZIPInputStream(input)).use { stream ->
            require(stream.readUnsignedByte() == 10) { "NBT root is not a compound" }
            stream.readUTF()
            @Suppress("UNCHECKED_CAST")
            return readPayload(stream, 10) as Map<String, Any>
        }
    }

    private fun readPayload(input: DataInputStream, type: Int): Any = when (type) {
        1 -> input.readByte()
        2 -> input.readShort()
        3 -> input.readInt()
        4 -> input.readLong()
        5 -> input.readFloat()
        6 -> input.readDouble()
        7 -> ByteArray(input.readInt()).also(input::readFully)
        8 -> input.readUTF()
        9 -> {
            val childType = input.readUnsignedByte()
            List(input.readInt()) { readPayload(input, childType) }
        }
        10 -> buildMap {
            while (true) {
                val childType = input.readUnsignedByte()
                if (childType == 0) break
                put(input.readUTF(), readPayload(input, childType))
            }
        }
        11 -> IntArray(input.readInt()) { input.readInt() }
        12 -> LongArray(input.readInt()) { input.readLong() }
        else -> error("Unsupported NBT tag $type")
    }
}
