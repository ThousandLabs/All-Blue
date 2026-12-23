package android.print

import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import java.io.File

/**
 * Écrit directement un document « imprimable » dans un fichier PDF, sans passer par la fenêtre
 * d'impression. Le fichier est dans ce paquet car Android réserve la création de ces deux réponses.
 */
object PdfDirect {
    fun ecrire(adapter: PrintDocumentAdapter, attributs: PrintAttributes, sortie: File, fini: (Boolean) -> Unit) {
        try {
            adapter.onStart()
            adapter.onLayout(null, attributs, null, object : PrintDocumentAdapter.LayoutResultCallback() {
                override fun onLayoutFinished(info: PrintDocumentInfo?, changed: Boolean) {
                    val fd = ParcelFileDescriptor.open(
                        sortie, ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE
                    )
                    adapter.onWrite(arrayOf(PageRange.ALL_PAGES), fd, CancellationSignal(), object : PrintDocumentAdapter.WriteResultCallback() {
                        override fun onWriteFinished(pages: Array<out PageRange>?) { runCatching { fd.close() }; adapter.onFinish(); fini(true) }
                        override fun onWriteFailed(error: CharSequence?) { runCatching { fd.close() }; adapter.onFinish(); fini(false) }
                    })
                }
                override fun onLayoutFailed(error: CharSequence?) { fini(false) }
            }, Bundle())
        } catch (e: Throwable) { fini(false) }
    }
}
