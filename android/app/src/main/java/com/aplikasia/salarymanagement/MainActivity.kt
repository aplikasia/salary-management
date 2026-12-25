package com.aplikasia.salarymanagement

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import com.huawei.hms.ads.AdListener
import com.huawei.hms.ads.AdParam
import com.huawei.hms.ads.BannerAdSize
import com.huawei.hms.ads.HwAds
import com.huawei.hms.ads.InterstitialAd
import com.huawei.hms.ads.banner.BannerView
import com.huawei.hms.api.ConnectionResult
import com.huawei.hms.api.HuaweiApiAvailability
import com.huawei.hms.iap.Iap
import com.huawei.hms.iap.IapClient
import com.huawei.hms.iap.entity.OrderStatusCode
import com.huawei.hms.iap.entity.OwnedPurchasesReq
import com.huawei.hms.iap.entity.ProductInfoReq
import com.huawei.hms.iap.entity.PurchaseIntentReq
import com.huawei.hms.iap.entity.StartIapActivityReq
import org.json.JSONObject
import java.io.File
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

class MainActivity : AppCompatActivity() {

    companion object {
        private const val HOST = "appassets.androidplatform.net"
        private const val START_URL = "https://$HOST/assets/index.html"
        private const val REQ_PURCHASE = 6666
        private const val SUB = IapClient.PriceType.IN_APP_SUBSCRIPTION
    }

    private lateinit var web: WebView
    private lateinit var banner: BannerView
    private var interstitial: InterstitialAd? = null
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var pendingProduct = ""

    private val fileChooser = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        fileCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r.resultCode, r.data))
        fileCallback = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        if (adsLive()) HwAds.init(this)

        web = findViewById(R.id.web)
        banner = findViewById(R.id.banner)
        banner.adId = BuildConfig.BANNER_ID
        banner.bannerAdSize = BannerAdSize.BANNER_SIZE_SMART

        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            setSupportMultipleWindows(false)
            // Ikut saiz tulisan sistem, tetapi hadkan pada 120% supaya susun atur kekal kemas
            textZoom = minOf((resources.configuration.fontScale * 100).toInt(), 120)
        }
        web.addJavascriptInterface(Bridge(), "SMNative")

        web.webViewClient = object : WebViewClientCompat() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                if (u.host == HOST) return false
                // Pautan luar (emel, laman web, iklan rumah) dibuka di luar app
                try { startActivity(Intent(Intent.ACTION_VIEW, u)) } catch (_: Exception) {}
                return true
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                return try { fileChooser.launch(params.createIntent()); true }
                catch (_: Exception) { fileCallback = null; false }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web.canGoBack()) web.goBack() else finish()
            }
        })

        if (savedInstanceState == null) web.loadUrl(START_URL) else web.restoreState(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); web.saveState(outState) }
    override fun onPause() { if (adsLive()) banner.pause(); super.onPause() }
    override fun onResume() { super.onResume(); if (adsLive()) banner.resume() }
    override fun onDestroy() { banner.destroy(); super.onDestroy() }

    private fun js(type: String, data: JSONObject) = runOnUiThread {
        web.evaluateJavascript("window.smNative&&smNative(${JSONObject.quote(type)},$data)", null)
    }

    private fun adParam() = AdParam.Builder().build()

    /** HMS Core ada pada peranti? Disemak senyap, tanpa dialog. */
    private val hmsOk: Boolean by lazy {
        try { HuaweiApiAvailability.getInstance().isHuaweiMobileServicesAvailable(this) == ConnectionResult.SUCCESS }
        catch (_: Throwable) { false }
    }

    /** Iklan hanya bila ID sebenar Petal Ads dimasukkan (bukan ID ujian) dan HMS Core ada. */
    private fun adsLive() = !BuildConfig.BANNER_ID.startsWith("test") && hmsOk

    inner class Bridge {
        @JavascriptInterface
        fun configureAds(json: String) {
            if (!adsLive()) return
            try {
                val o = JSONObject(json)
                val opts = HwAds.getRequestOptions().toBuilder()
                    .setNonPersonalizedAd(if (o.optBoolean("personalized")) 0 else 1)
                    .setAdContentClassification(o.optString("contentClassification", "A"))
                    .build()
                HwAds.setRequestOptions(opts)
            } catch (_: Exception) {}
        }

        @JavascriptInterface
        fun setBanner(state: String) = runOnUiThread {
            if (state == "show" && adsLive()) {
                if (banner.visibility != View.VISIBLE) { banner.visibility = View.VISIBLE; banner.loadAd(adParam()) }
            } else {
                banner.visibility = View.GONE
            }
        }

        @JavascriptInterface
        fun showInterstitial() = runOnUiThread {
            if (!adsLive()) return@runOnUiThread
            val ad = InterstitialAd(this@MainActivity)
            ad.adId = BuildConfig.INTERSTITIAL_ID
            ad.adListener = object : AdListener() {
                override fun onAdLoaded() { if (!isFinishing) ad.show(this@MainActivity) }
            }
            interstitial = ad
            ad.loadAd(adParam())
        }

        @JavascriptInterface
        fun purchase(productId: String) = runOnUiThread {
            if (!hmsOk) { js("purchase", JSONObject().put("ok", false)); return@runOnUiThread }
            pendingProduct = productId
            val req = PurchaseIntentReq().apply {
                this.productId = productId
                priceType = SUB
                developerPayload = "salary-management"
            }
            Iap.getIapClient(this@MainActivity).createPurchaseIntent(req)
                .addOnSuccessListener { r ->
                    val st = r.status
                    if (st != null && st.hasResolution()) {
                        try { st.startResolutionForResult(this@MainActivity, REQ_PURCHASE) }
                        catch (_: Exception) { js("purchase", JSONObject().put("ok", false)) }
                    } else js("purchase", JSONObject().put("ok", false))
                }
                .addOnFailureListener { js("purchase", JSONObject().put("ok", false)) }
        }

        /** ids dipisah koma. Langganan dikira aktif jika subIsvalid = true. */
        @JavascriptInterface
        fun restorePurchases(ids: String, manual: Boolean) {
            if (!hmsOk) { if (manual) js("restore", JSONObject().put("owned", false).put("manual", true)); return }
            val want = ids.split(",").map { it.trim() }.toSet()
            val req = OwnedPurchasesReq().apply { priceType = SUB }
            Iap.getIapClient(this@MainActivity).obtainOwnedPurchases(req)
                .addOnSuccessListener { r ->
                    var active: String? = null
                    val sigs = r.inAppSignature ?: emptyList()
                    r.inAppPurchaseDataList?.forEachIndexed { i, raw ->
                        try {
                            // Abaikan rekod yang tandatangannya tidak sah (data pembelian dipalsukan)
                            if (!verifyPurchase(raw, sigs.getOrNull(i), r.signatureAlgorithm)) return@forEachIndexed
                            val d = JSONObject(raw)
                            val pid = d.optString("productId")
                            if (pid in want && d.optBoolean("subIsvalid", false)) active = pid
                        } catch (_: Exception) {}
                    }
                    js("restore", JSONObject().put("owned", active != null).put("productId", active ?: "")
                        .put("checked", true).put("manual", manual))
                }
                .addOnFailureListener {
                    if (manual) js("restore", JSONObject().put("owned", false).put("manual", true))
                }
        }

        @JavascriptInterface
        fun queryPrice(ids: String) {
            if (!hmsOk) return
            val req = ProductInfoReq().apply {
                priceType = SUB
                productIds = ids.split(",").map { it.trim() }
            }
            Iap.getIapClient(this@MainActivity).obtainProductInfo(req)
                .addOnSuccessListener { r ->
                    val m = JSONObject()
                    r.productInfoList?.forEach { m.put(it.productId, it.price) }
                    js("price", JSONObject().put("prices", m))
                }
        }

        @JavascriptInterface
        fun manageSubscriptions() = runOnUiThread {
            if (!hmsOk) return@runOnUiThread
            val req = StartIapActivityReq().apply { type = StartIapActivityReq.TYPE_SUBSCRIBE_MANAGER_ACTIVITY }
            Iap.getIapClient(this@MainActivity).startIapActivity(req)
                .addOnSuccessListener { it.startActivity(this@MainActivity) }
                .addOnFailureListener {
                    Toast.makeText(this@MainActivity, "Tidak dapat membuka halaman langganan", Toast.LENGTH_SHORT).show()
                }
        }

        /** Simpan fail dari app web. mode "download": ke folder Downloads. mode "open": buka terus. */
        @JavascriptInterface
        fun saveFile(base64: String, name: String, mime: String, mode: String) {
            try {
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                val safe = name.replace(Regex("[^A-Za-z0-9._ -]"), "_")
                if (mode == "open") {
                    val dir = File(cacheDir, "shared").apply { mkdirs() }
                    val f = File(dir, safe).apply { writeBytes(bytes) }
                    openUri(FileProvider.getUriForFile(this@MainActivity, "$packageName.files", f), mime)
                    return
                }
                val uri: Uri = if (Build.VERSION.SDK_INT >= 29) {
                    val cv = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, safe)
                        put(MediaStore.MediaColumns.MIME_TYPE, mime)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SalaryManagement")
                    }
                    val u = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)!!
                    contentResolver.openOutputStream(u)!!.use { it.write(bytes) }
                    u
                } else {
                    val dir = File(getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "").apply { mkdirs() }
                    val f = File(dir, safe).apply { writeBytes(bytes) }
                    FileProvider.getUriForFile(this@MainActivity, "$packageName.files", f)
                }
                runOnUiThread { Toast.makeText(this@MainActivity, "Disimpan: Downloads/SalaryManagement/$safe", Toast.LENGTH_LONG).show() }
                if (mime == "application/pdf") openUri(uri, mime)
            } catch (e: Exception) {
                runOnUiThread { Toast.makeText(this@MainActivity, "Fail tidak dapat disimpan", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    private fun openUri(uri: Uri, mime: String) = runOnUiThread {
        try {
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (_: Exception) {}
    }

    @Deprecated("Diperlukan oleh HUAWEI IAP startResolutionForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_PURCHASE) return
        if (data == null) { js("purchase", JSONObject().put("cancelled", true)); return }
        val r = Iap.getIapClient(this).parsePurchaseResultInfoFromIntent(data)
        when (r.returnCode) {
            OrderStatusCode.ORDER_STATE_SUCCESS ->
                if (verifyPurchase(r.inAppPurchaseData, r.inAppDataSignature, r.signatureAlgorithm))
                    js("purchase", JSONObject().put("ok", true).put("productId", pendingProduct))
                else js("purchase", JSONObject().put("ok", false))
            // Sudah dimiliki: semak semula dengan Huawei (termasuk tandatangan) sebelum dianggap aktif
            OrderStatusCode.ORDER_PRODUCT_OWNED -> Bridge().restorePurchases(pendingProduct, true)
            OrderStatusCode.ORDER_STATE_CANCEL ->
                js("purchase", JSONObject().put("cancelled", true))
            else -> js("purchase", JSONObject().put("ok", false))
        }
    }

    /**
     * Sahkan tandatangan data pembelian Huawei dengan kunci awam IAP (AppGallery Connect >
     * In-App Purchases > Settings). Kunci dibekalkan melalui secret SM_IAP_PUBLIC_KEY.
     * Jika kunci belum ditetapkan, semakan dilangkau supaya app masih berfungsi.
     */
    private fun verifyPurchase(data: String?, sig: String?, alg: String?): Boolean {
        val key = BuildConfig.IAP_PUBLIC_KEY.trim()
        if (key.isEmpty()) return data != null
        if (data.isNullOrEmpty() || sig.isNullOrEmpty()) return false
        return try {
            val pub = KeyFactory.getInstance("RSA")
                .generatePublic(X509EncodedKeySpec(Base64.decode(key, Base64.DEFAULT)))
            val algo = if (alg != null && alg.contains("PSS", ignoreCase = true)) "SHA256withRSA/PSS" else "SHA256withRSA"
            Signature.getInstance(algo).run {
                initVerify(pub)
                update(data.toByteArray(Charsets.UTF_8))
                verify(Base64.decode(sig, Base64.DEFAULT))
            }
        } catch (_: Exception) { false }
    }
}
