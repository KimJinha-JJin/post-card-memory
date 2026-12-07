package com.postcardmemory.ui.detail

import android.icu.text.BreakIterator
import java.util.Locale

internal object TapeNamePolicy {
    const val MAX=12
    fun count(text:String):Int {
        val iterator=BreakIterator.getCharacterInstance(Locale.ROOT);iterator.setText(text)
        var n=0;while(iterator.next()!=BreakIterator.DONE)n++
        return n
    }
    fun saved(input:String,previous:String):String? {
        val clean=input.trim().ifEmpty {previous}
        return clean.takeIf {count(it)<=MAX}
    }
}
