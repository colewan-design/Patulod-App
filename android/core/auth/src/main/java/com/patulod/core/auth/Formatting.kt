package com.patulod.core.auth

/** "+639171234567" as "0917 123 4567", the way people here write it. */
fun formatMobile(e164: String?): String {
    if (e164 == null || !Regex("""\+639\d{9}""").matches(e164)) return e164.orEmpty()
    val local = "0" + e164.drop(3)
    return "${local.substring(0, 4)} ${local.substring(4, 7)} ${local.substring(7)}"
}

/** "Ana Marie Santos" → "Ana". */
fun firstName(name: String?): String = name?.trim()?.substringBefore(' ').orEmpty()
