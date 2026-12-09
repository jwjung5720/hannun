package app.hannun.core.data.content

import android.util.JsonReader
import android.util.JsonToken
import org.json.JSONObject
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** JSONObject is lenient by itself; reject ambiguous input before constructing the tree. */
internal fun strictPackJson(
    bytes: ByteArray,
    path: String,
): JSONObject {
    try {
        val text =
            Charsets.UTF_8
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        JsonReader(StringReader(text)).use { reader ->
            reader.isLenient = false
            consumeJson(reader, path, 0)
            require(reader.peek() == JsonToken.END_DOCUMENT) { "trailing content" }
        }
        return JSONObject(text)
    } catch (failure: Exception) {
        throw PackValidationException(path, "malformed JSON: ${failure.message}")
    }
}

private fun consumeJson(
    reader: JsonReader,
    path: String,
    depth: Int,
) {
    require(depth <= 32) { "JSON nesting limit" }
    when (reader.peek()) {
        JsonToken.BEGIN_OBJECT -> {
            reader.beginObject()
            val names = mutableSetOf<String>()
            while (reader.hasNext()) {
                val name = reader.nextName()
                require(names.add(name)) { "duplicate key at $path.$name" }
                consumeJson(reader, "$path.$name", depth + 1)
            }
            reader.endObject()
        }
        JsonToken.BEGIN_ARRAY -> {
            reader.beginArray()
            var index = 0
            while (reader.hasNext()) consumeJson(reader, "$path[${index++}]", depth + 1)
            reader.endArray()
        }
        JsonToken.STRING, JsonToken.NUMBER -> reader.nextString()
        JsonToken.BOOLEAN -> reader.nextBoolean()
        JsonToken.NULL -> reader.nextNull()
        else -> error("unexpected JSON token at $path")
    }
}
