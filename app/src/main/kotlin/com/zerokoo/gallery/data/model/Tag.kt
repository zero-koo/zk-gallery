package com.zerokoo.gallery.data.model

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

private const val SEPARATOR = '/'
private const val MARK = '#'
private val BLANKS = Regex("""[\s\p{Z}\p{Cc}]+""")

/** 너비가 없어 눈에 보이지 않는 빈칸. 남기면 똑같아 보이는 태그가 둘이 된다. */
private val INVISIBLE = Regex("[\u200B\u2060\uFEFF]")

/** 태그의 이름. 위의 태그부터 빗금으로 잇는다. 규칙과 까닭은 docs/adr/0032 에 있다. [text] 는 화면에 보이는 그대로다. */
data class TagPath(
    val text: String,
) {
    /** 같은 태그인지는 이것으로 견준다. */
    val key: String = text.folded()

    val names: List<String> get() = text.split(SEPARATOR)

    /** 위의 태그. 맨 위의 태그면 null. */
    val parent: TagPath? get() = text.substringBeforeLast(SEPARATOR, "").takeIf { it.isNotEmpty() }?.let(::TagPath)

    /** [other] 의 아래에 있는지. 자기 자신은 아니다. */
    fun isUnder(other: TagPath): Boolean = key.length > other.key.length && key[other.key.length] == SEPARATOR && key.startsWith(other.key)

    operator fun plus(name: String): TagPath = TagPath("$text$SEPARATOR$name")

    companion object {
        /** 적을 때의 한도. 위의 태그의 이름을 바꾸면 아래의 것은 이보다 길어질 수 있다. */
        const val MAX_LENGTH = 100

        fun read(typed: String): TypedTag {
            val names = typed.names().filter { it.isNotEmpty() }
            val text = names.joinToString("$SEPARATOR")
            return when {
                names.isEmpty() -> TypedTag.Empty
                MARK in text -> TypedTag.MarkInside
                text.codePointCount(0, text.length) > MAX_LENGTH -> TypedTag.TooLong
                else -> TypedTag.Usable(TagPath(text))
            }
        }

        /** 찾을 글. [key] 에 이것이 들어 있는 태그를 찾는다. 「with/」처럼 적는 도중의 빗금은 남긴다. */
        fun searchKey(typed: String): String = typed.names().joinToString("$SEPARATOR").folded()

        private fun String.names(): List<String> =
            Normalizer
                .normalize(this, Normalizer.Form.NFC)
                .replace(INVISIBLE, "")
                .replace(BLANKS, " ")
                .trimStart(' ', MARK)
                .split(SEPARATOR)
                .map { it.trim() }

        private fun String.folded(): String = Normalizer.normalize(lowercase(Locale.ROOT), Normalizer.Form.NFC)
    }
}

/** 글 칸에 적은 것을 태그로 읽은 것. */
sealed interface TypedTag {
    data class Usable(
        val path: TagPath,
    ) : TypedTag

    data object Empty : TypedTag

    /** 맨 앞이 아닌 곳에 # 이 있다. */
    data object MarkInside : TypedTag

    data object TooLong : TypedTag
}

/** 목록의 태그. 장수와 표지는 지금 볼 수 있는 사진으로 세고, 아래의 태그를 단 사진까지 한 번씩만 센다. */
data class Tag(
    val id: Long,
    val path: TagPath,
    val count: Int,
    /** 가장 최근에 찍은 사진. 볼 수 있는 사진이 없으면 null. */
    val cover: GridPhoto?,
)

/** 고른 사진 가운데 [photos] 장에 이 태그를 바로 달았다. 아래의 태그를 단 것은 세지 않는다. */
data class TagOnPhotos(
    val id: Long,
    val path: TagPath,
    val photos: Int,
)

/** 태그 하나와 그 태그로 볼 사진. [photoIds] 에는 아래의 태그를 단 사진과, 지금은 볼 수 없는 사진도 있다. */
data class TagContents(
    val path: TagPath,
    val photoIds: Set<Long>,
    /** 아래에 있는 태그의 수. */
    val lowerCount: Int,
    /** 이 태그와 그 아래를 뺀 나머지의 [TagPath.key]. 이름을 이 가운데 하나로 바꾸면 둘이 합쳐진다. */
    val otherKeys: Set<String>,
)

/** 위의 태그 바로 뒤에 그 아래의 태그가 오는 차례. 같은 층에서는 사용자의 언어로 가나다순이다. */
fun tagOrder(): Comparator<TagPath> {
    val collator = Collator.getInstance()
    return Comparator { a, b ->
        val left = a.names
        val right = b.names
        val differs = left.indices.firstOrNull { it >= right.size || !left[it].equals(right[it], ignoreCase = true) }
        when {
            differs == null -> left.size - right.size
            differs >= right.size -> 1
            else -> collator.compare(left[differs], right[differs]).takeIf { it != 0 } ?: left[differs].compareTo(right[differs])
        }
    }
}
