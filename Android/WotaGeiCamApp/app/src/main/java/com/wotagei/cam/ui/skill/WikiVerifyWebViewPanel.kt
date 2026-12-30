package com.wotagei.cam.ui.skill

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.wotagei.cam.R
import com.wotagei.cam.skill.WikiCategoryJson
import com.wotagei.cam.ui.design.GlassSurface
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.WotaShape
import java.util.concurrent.atomic.AtomicBoolean

private const val BRIDGE_NAME = "wotaVerifyBridge"

/**
 * 按需人机验证面板：仅在快速拉取遇到 Cloudflare 验证时由用户同意拉取后弹出。
 *
 * 严格执行用户第 10 条要求：
 * - 只使用 Android 系统自带 `android.webkit.WebView`，不打包任何第三方浏览器内核/组件；
 * - 仅在本面板进入组合时创建 WebView，退出时立即 `destroy()` 并清除历史、缓存与 Cookie，绝不常驻/预加载；
 * - 绝不尝试自动求解或绕过 CAPTCHA / Cloudflare 验证，由用户在可见界面里手动完成；
 * - 用户手动通过验证后，从当前已验证页面 DOM 提取 `#mw-pages` 分类条目并同源翻页，不再请求匿名 `/api.php`。
 */
@Composable
fun WikiVerifyWebViewPanel(
    startUrl: String,
    onDismiss: () -> Unit,
    onTitlesExtracted: (List<String>) -> Unit
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val delivered = remember { AtomicBoolean(false) }
    val extracting = remember { AtomicBoolean(false) }
    val webViewBox = remember { arrayOfNulls<WebView>(1) }
    var disposed by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("正在加载验证页面…") }

    DisposableEffect(Unit) {
        onDispose {
            disposed = true
            webViewBox[0]?.let { wv ->
                runCatching {
                    wv.stopLoading()
                    wv.loadUrl("about:blank")
                    wv.clearHistory()
                    wv.removeJavascriptInterface(BRIDGE_NAME)
                    wv.removeAllViews()
                    (wv.parent as? ViewGroup)?.removeView(wv)
                    wv.clearCache(true)
                    wv.clearFormData()
                    wv.destroy()
                }
                webViewBox[0] = null
            }
            runCatching {
                val cm = CookieManager.getInstance()
                cm.removeAllCookies(null)
                cm.flush()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            dismissOnBackPress = true
        )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .fillMaxHeight(0.90f),
                tier = WotaGlass.regular,
                corner = WotaShape.menu,
                tint = Color(0xFF10151F),
                alphaOverride = 0.92f,
                borderAlphaOverride = 0.35f
            ) {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.skill_picker_verify_title),
                                color = Color(0xFFF8FAFC),
                                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = status,
                                color = Color(0xFF94A3B8),
                                style = TextStyle(fontSize = 10.sp),
                                maxLines = 1
                            )
                        }
                        TextButton(onClick = {
                            val wv = webViewBox[0] ?: return@TextButton
                            if (extracting.compareAndSet(false, true)) {
                                status = "正在尝试提取技列表…"
                                wv.evaluateJavascript(EXTRACT_JS, null)
                            }
                        }) {
                            Text(
                                text = stringResource(R.string.skill_picker_btn_extract_now),
                                color = Color(0xFF93C5FD),
                                fontSize = 12.sp
                            )
                        }
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = stringResource(R.string.skill_picker_btn_cancel),
                                color = Color(0xFFCBD5E1),
                                fontSize = 12.sp
                            )
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black)
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                createVerifyWebView(
                                    context = ctx,
                                    startUrl = startUrl,
                                    mainHandler = mainHandler,
                                    delivered = delivered,
                                    extracting = extracting,
                                    webViewBox = webViewBox,
                                    onExtracted = { titles ->
                                        if (!disposed) onTitlesExtracted(titles)
                                    },
                                    onStatus = { status = it }
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

private class ExtractBridge(
    private val mainHandler: Handler,
    private val delivered: AtomicBoolean,
    private val extracting: AtomicBoolean,
    private val onExtracted: (List<String>) -> Unit,
    private val onStatus: (String) -> Unit
) {
    @JavascriptInterface
    fun progress(message: String) {
        if (message.isNotBlank()) mainHandler.post { onStatus(message) }
    }

    @JavascriptInterface
    fun deliver(payload: String) {
        val titles = runCatching { WikiCategoryJson.parseStringArray(payload) }.getOrDefault(emptyList())
        if (titles.isEmpty()) {
            extracting.set(false)
            mainHandler.post { onStatus("未提取到技条目，请确认验证已通过后点击「立即提取」") }
            return
        }
        if (!delivered.compareAndSet(false, true)) return
        extracting.set(false)
        mainHandler.post { onExtracted(titles) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createVerifyWebView(
    context: Context,
    startUrl: String,
    mainHandler: Handler,
    delivered: AtomicBoolean,
    extracting: AtomicBoolean,
    webViewBox: Array<WebView?>,
    onExtracted: (List<String>) -> Unit,
    onStatus: (String) -> Unit
): WebView {
    val wv = WebView(context)
    webViewBox[0] = wv
    wv.setBackgroundColor(AndroidColor.BLACK)
    val settings = wv.settings
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.cacheMode = WebSettings.LOAD_NO_CACHE
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    settings.setGeolocationEnabled(false)
    settings.saveFormData = false
    settings.mediaPlaybackRequiresUserGesture = true

    val cookieManager = CookieManager.getInstance()
    cookieManager.setAcceptCookie(true)
    cookieManager.setAcceptThirdPartyCookies(wv, true)

    wv.addJavascriptInterface(
        ExtractBridge(mainHandler, delivered, extracting, onExtracted, onStatus),
        BRIDGE_NAME
    )
    wv.webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            return !WikiCategoryJson.isAllowedVerifyHost(request.url?.host)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            val u = url ?: return
            if (!u.contains("huijiwiki.com", ignoreCase = true)) return
            // 仅检测页面状态：若仍处于人机验证页，绝不自动点击/尝试求解；只等用户手动完成。
            val probe = "(function(){var t=(document.title||'');var b=(document.body?document.body.innerText:'');" +
                "var h=(document.documentElement?document.documentElement.innerHTML.slice(0,8000):'');" +
                "if(/just a moment|verify you are human|checking your browser|请稍候|进行安全验证|启用 javascript 和 cookie/i.test(t))return 'verify';" +
                "if(document.querySelector('#challenge-stage,#challenge-form,#cf-chl-widget,#challenge-running')||" +
                "/challenges\\.cloudflare-cn\\.com|challenges\\.cloudflare\\.com|_cf_chl_opt/i.test(h)||" +
                "/checking your browser|请稍候|启用 javascript 和 cookie/i.test(b.slice(0,400)))return 'verify';" +
                "return (document.querySelector('#mw-pages')||document.querySelector('.mw-category')||" +
                "document.querySelector('#mw-normal-catlinks'))?'ready':'other';})()"
            view?.evaluateJavascript(probe) { raw ->
                val pageState = raw?.trim()?.trim('"') ?: "other"
                if (pageState == "ready") {
                    onStatus("验证已通过，正在提取技列表…")
                    if (extracting.compareAndSet(false, true)) {
                        view.evaluateJavascript(EXTRACT_JS, null)
                    }
                } else if (pageState == "verify") {
                    onStatus("请先在下方完成人机验证，通过后将自动提取")
                } else {
                    onStatus("页面加载中，若已通过验证可点「立即提取」")
                }
            }
        }
    }
    wv.loadUrl(startUrl)
    return wv
}

private const val EXTRACT_JS = """
(function(){
  var titles = [];
  var seen = {};
  var visited = {};
  var pages = 0;
  var NS_RE = /^(分类|Category|Special|Help|File|Image|Template|Talk|User|Project|MediaWiki|Module|Portal)\s*[:：]/i;
  function decodeHtml(s) {
    try {
      var ta = document.createElement('textarea');
      ta.innerHTML = s;
      return ta.value;
    } catch(e) { return s; }
  }
  function reportProgress(msg) {
    try {
      if (window.wotaVerifyBridge && window.wotaVerifyBridge.progress) {
        window.wotaVerifyBridge.progress(msg);
      }
    } catch(e) {}
  }
  function finish() {
    try {
      if (window.wotaVerifyBridge) {
        window.wotaVerifyBridge.deliver(JSON.stringify(titles));
      }
    } catch(e) {}
  }
  function findPagesRoot(doc) {
    return doc.getElementById('mw-pages') || doc.querySelector('.mw-pages') || doc.querySelector('.mw-category');
  }
  function normalizeNextHref(href) {
    if (!href) return null;
    try {
      var u = new URL(href, window.location.href);
      var h = (u.hostname || '').toLowerCase();
      if (h !== 'huijiwiki.com' && !h.endsWith('.huijiwiki.com')) return null;
      return u.pathname + u.search;
    } catch(e) { return null; }
  }
  function extractNextHref(root) {
    if (!root) return null;
    var links = root.querySelectorAll('a[href]');
    for (var i = 0; i < links.length; i++) {
      var href = links[i].getAttribute('href') || '';
      if (href.indexOf('pagefrom=') >= 0) {
        return normalizeNextHref(href);
      }
    }
    return null;
  }
  function collectFromDoc(doc) {
    var root = findPagesRoot(doc);
    if (!root) return null;
    var nodes = root.querySelectorAll('li a');
    for (var i = 0; i < nodes.length; i++) {
      var a = nodes[i];
      var href = a.getAttribute('href') || '';
      if (!href || href.charAt(0) === '#' || href.indexOf('pagefrom=') >= 0) continue;
      try {
        if (a.closest && a.closest('.mw-pages-nav, .mw-pager, .mw-category-toc, .printfooter, #catlinks, #mw-subcategories')) continue;
      } catch(e) {}
      var raw = a.getAttribute('title');
      if (!raw) raw = a.textContent || '';
      var t = decodeHtml(raw).replace(/\s+/g, ' ').trim();
      if (!t) continue;
      if (NS_RE.test(t)) continue;
      if (!seen[t]) { seen[t] = 1; titles.push(t); }
    }
    return extractNextHref(root);
  }
  function fetchNext(href) {
    if (pages >= 25 || !href) { finish(); return; }
    if (visited[href]) { finish(); return; }
    visited[href] = 1;
    pages++;
    reportProgress('正在提取第 ' + (pages + 1) + ' 页…');
    fetch(href, { credentials: 'same-origin', cache: 'no-store' })
      .then(function(r) {
        if (!r.ok) throw new Error('HTTP ' + r.status);
        return r.text();
      })
      .then(function(html) {
        if (/just a moment|_cf_chl_opt|challenges\.cloudflare-cn\.com|请稍候/i.test(html)) {
          finish();
          return;
        }
        var doc = new DOMParser().parseFromString(html, 'text/html');
        var next = collectFromDoc(doc);
        if (next && pages < 25 && !visited[next]) {
          fetchNext(next);
        } else {
          finish();
        }
      })
      .catch(function() { finish(); });
  }
  var firstNext = collectFromDoc(document);
  if (titles.length > 0) reportProgress('正在提取后续分页…');
  if (firstNext) {
    fetchNext(firstNext);
  } else {
    finish();
  }
})();
"""
