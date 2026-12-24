package com.grcarmenaty.lifegame.ui.common

/**
 * A daemon's line, ready to show: in quotation marks, with titles quoted
 * inside it turned to single ones so “‘Run a 10k’ is ready” doesn't
 * open with two marks in a row.
 */
fun spoken(line: String): String = "“" + line.trim().replace('“', '‘').replace('”', '’') + "”"
