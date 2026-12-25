package com.zerokoo.gallery.data.crash

import java.util.Collections
import java.util.IdentityHashMap
import javax.inject.Inject

/**
 * 오류에서 적어도 되는 것만 골라 적는다. 예외의 클래스, 앱과 안드로이드의 스택, 사진의 숫자 id 다.
 * 메시지에는 사진과 앨범의 이름이 든다. 이름은 모양을 정할 수 없어 지우지 못하므로 메시지를 옮겨 적지 않는다.
 */
class CrashRedactor
    @Inject
    constructor() {
        fun redact(throwable: Throwable): String =
            buildString {
                val written = Collections.newSetFromMap(IdentityHashMap<Throwable, Boolean>())
                var current: Throwable? = throwable
                while (current != null && written.add(current)) {
                    appendLine(current.javaClass.name)
                    PHOTO_ID.findAll(current.message.orEmpty()).forEach { appendLine("  photo: ${it.groupValues[1]}") }
                    current.stackTrace
                        .filter { frame -> ALLOWED_PACKAGES.any(frame.className::startsWith) }
                        .take(MAX_FRAMES)
                        .forEach { appendLine("    at ${it.className}.${it.methodName}(${it.fileName ?: "?"}:${it.lineNumber})") }
                    current = current.cause
                }
            }

        private companion object {
            const val MAX_FRAMES = 20
            val PHOTO_ID = Regex("""content://media/[^/\s]+/images/media/(\d+)""")
            val ALLOWED_PACKAGES = listOf("com.zerokoo.gallery.", "android.", "androidx.", "com.android.", "java.")
        }
    }
