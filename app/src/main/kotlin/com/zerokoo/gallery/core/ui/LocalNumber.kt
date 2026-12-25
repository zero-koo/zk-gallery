package com.zerokoo.gallery.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

/** 기기 언어의 숫자와 자릿점으로 쓴 수. */
@Composable
fun localNumber(number: Int): String = String.format(LocalConfiguration.current.locales[0], "%,d", number)
