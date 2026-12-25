@file:OptIn(ExperimentalWasmJsInterop::class)

package com.devbot.potfolio.toys

internal actual fun keepNewLine(from: () -> Int): () -> Unit = keepNewLineJs(from)

// Compose types through an element of the page that holds the field's words, and asks the browser where a letter goes. For
// Chrome an empty line at the end is no line, so it says: at the end of the one before. And of an Enter it only knows a frame
// or two later. In both cases Compose is told nothing here, and goes by its own cursor. To delete something it has to be told.
private fun keepNewLineJs(from: () -> Int): () -> Unit = js(
    """{
    let entered = 0;
    const key = (event) => { if (event.key === 'Enter') entered = event.timeStamp; };
    const input = (event) => {
        const start = from(), end = event.composedPath()[0].textContent.length;
        if (/^insert(Text|CompositionText)$/.test(event.inputType)) {
            if (start >= 0 || event.timeStamp - entered < 500) event.getTargetRanges = () => [];
        } else if (start >= 0) {
            event.getTargetRanges = () => [{ startOffset: start, endOffset: end }];
        }
    };
    document.addEventListener('keydown', key, true);
    document.addEventListener('beforeinput', input, true);
    return () => {
        document.removeEventListener('keydown', key, true);
        document.removeEventListener('beforeinput', input, true);
    };
}""",
)
