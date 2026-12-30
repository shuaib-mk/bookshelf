package app.q04ti.shelf.compose

import androidx.compose.ui.platform.UriHandler

internal const val coffeeUrl="https://buymeacoffee.com/q04ti"

internal fun openCoffee(browser:UriHandler,lib:Library){
 try{
 browser.openUri(coffeeUrl)
 }catch(_:IllegalArgumentException){lib.error="Open $coffeeUrl in your browser."}
 catch(_:SecurityException){lib.error="Open $coffeeUrl in your browser."}
 catch(_:android.content.ActivityNotFoundException){lib.error="Open $coffeeUrl in your browser."}
}
