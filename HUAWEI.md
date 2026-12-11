# SALARY MANAGEMENT: Panduan Huawei AppGallery

Versi web: https://aplikasia.github.io/salary-management/
Dasar privasi (URL untuk borang AppGallery): https://aplikasia.github.io/salary-management/privacy.html

## 1. Senarai semak AppGallery

| Perkara | Status dalam app | Tindakan anda |
|---|---|---|
| Dasar privasi dalam app + URL awam | Ada (`privacy.html`, Tetapan > Maklumat) | Masukkan URL di AppGallery Connect |
| Persetujuan privasi pada pembukaan pertama | Ada (halaman depan, wajib tanda sebelum Mula) | - |
| Terma & syarat | Ada | - |
| Penafian "cadangan dan panduan sahaja" | Halaman depan, Dashboard, Laporan, PDF, Tetapan | - |
| Tiada nama atau logo agensi kerajaan | Ya: guna "cukai" dan "pihak berkuasa cukai" sahaja | Jangan letak nama agensi dalam tajuk/penerangan/tangkapan skrin |
| Label "IKLAN" pada iklan | Ada | - |
| Pilihan iklan tidak diperibadikan | Tetapan > Iklan | - |
| Padam semua data | Tetapan > Data anda | - |
| Hubungi pembangun | Tetapan > Maklumat (emel) | - |
| Pembelian digital melalui HUAWEI IAP | Jambatan sedia (lihat bahagian 3) | Cipta produk dalam konsol IAP |
| Rating umur | Untuk dewasa | Pilih 18+ / "Adults" dalam soal selidik rating |
| Kategori | Finance / Kewangan | - |

## 2. Iklan dan sasaran

**Dalam aplikasi (pendapatan iklan):**
- Sepanduk (banner) di bawah skrin pada Dashboard, Rekod, Pelepasan dan Laporan.
- Iklan antara-halaman (interstitial) hanya selepas pengguna jana PDF, paling kerap sekali setiap 3 minit, dan tidak dalam minit pertama.
- Tiada iklan pada halaman depan, Profil, Ansuran, Tetapan dan Terma.
- Kandungan iklan disasarkan kepada kategori kewangan peribadi: insurans, simpanan, pelaburan, hartanah, e-hailing, bisnes kecil (`AD_TARGET` dalam `index.html`).
- Dalam Petal Ads Publisher Service, sekat kategori: perjudian, pinjaman tidak berlesen, kripto berisiko tinggi, kandungan dewasa.

**Promosi app (jika buat kempen Petal Ads untuk dapat pengguna):**
- Negara: Malaysia
- Umur: 21 hingga 55
- Minat: kewangan, insurans, hartanah, kereta, e-hailing, bisnes kecil
- Waktu terbaik: Januari hingga April (musim isi borang cukai)

## 3. Premium (langganan tanpa iklan)

Konsol IAP > Product Management > Products > Add Product, jenis **Auto-renewable subscription**, kedua-dua dalam satu kumpulan langganan bernama `premium`:

| Product ID | Tempoh | Harga cadangan |
|---|---|---|
| `sm_premium_monthly` | 1 bulan | MYR 3.90 |
| `sm_premium_yearly` | 1 tahun | MYR 29.90 (jimat kira-kira 36%) |

- Mata wang asas: MYR. Huawei menukar harga ke mata wang tempatan pengguna; app memaparkan harga yang dihantar oleh Huawei.
- App memanggil `SMNative.purchase(id)`; Android menjawab `smNative('purchase', {ok:true, productId})`.
- Setiap kali app dibuka, `restorePurchases` menyemak langganan yang masih sah (`subIsvalid`). Jika tamat atau dibatalkan, Premium dimatikan dan iklan kembali.
- Butang **Urus langganan** membuka halaman pengurusan langganan Huawei (keperluan semakan AppGallery).

## 4. Projek APK

Projek Android ada dalam folder `android/`. GitHub Actions (`.github/workflows/android.yml`) membina APK setiap kali `index.html` atau `android/` berubah. Muat turun APK dari tab **Actions** > run terkini > **Artifacts**.

Rahsia GitHub (Settings > Secrets and variables > Actions):

| Rahsia | Kegunaan |
|---|---|
| `SM_KEYSTORE_BASE64`, `SM_KEYSTORE_PASSWORD`, `SM_KEY_ALIAS`, `SM_KEY_PASSWORD` | Tandatangan APK release |
| `AGCONNECT_SERVICES_JSON` | Isi fail agconnect-services.json (untuk IAP) |
| `SM_BANNER_ID`, `SM_INTERSTITIAL_ID` | ID iklan sebenar Petal Ads |

## 5. Jambatan Android (WebView)

App web memanggil kaedah berikut pada `window.SMNative` (Kotlin `@JavascriptInterface`):

| Kaedah | Fungsi |
|---|---|
| `configureAds(json)` | `{personalized, keywords[], contentClassification, childProtection}` |
| `setBanner("show"\|"hide")` | Tunjuk atau sorok sepanduk bawah |
| `showInterstitial()` | Iklan antara-halaman |
| `purchase(productId)` | Mula langganan IAP |
| `restorePurchases(ids, manual)` | Semak langganan yang masih sah (ids dipisah koma) |
| `queryPrice(ids)` | Dapatkan harga tempatan |
| `manageSubscriptions()` | Buka halaman urus langganan Huawei |

Kod Android menjawab dengan `webView.evaluateJavascript("smNative('jenis', {...})", null)`:
`purchase` {ok|cancelled, orderId}, `restore` {owned, checked, manual}, `price` {price}.

### Rangka Kotlin (semak dengan dokumentasi HMS terkini)

```kotlin
// build.gradle (app): implementation 'com.huawei.hms:ads-lite:<versi>' dan 'com.huawei.hms:iap:<versi>'
// Layout: LinearLayout menegak -> WebView (weight=1) + BannerView (gone secara lalai)

class MainActivity : AppCompatActivity() {
  lateinit var web: WebView; lateinit var banner: BannerView
  var interstitial: InterstitialAd? = null
  var nonPersonal = 1  // 1 = tidak diperibadikan (lalai)

  override fun onCreate(b: Bundle?) {
    super.onCreate(b); setContentView(R.layout.main)
    HwAds.init(this)
    web = findViewById(R.id.web); banner = findViewById(R.id.banner)
    banner.adId = "testw6vs28auh3"          // ID ujian; ganti dengan ID sebenar
    banner.bannerAdSize = BannerAdSize.BANNER_SIZE_SMART
    web.settings.javaScriptEnabled = true; web.settings.domStorageEnabled = true
    web.addJavascriptInterface(Bridge(), "SMNative")
    web.loadUrl("https://aplikasia.github.io/salary-management/")
  }
  fun js(type: String, json: String) = runOnUiThread { web.evaluateJavascript("smNative('$type',$json)", null) }

  inner class Bridge {
    @JavascriptInterface fun configureAds(json: String) {
      val o = JSONObject(json); nonPersonal = if (o.optBoolean("personalized")) 0 else 1
      HwAds.setRequestOptions(HwAds.getRequestOptions().toBuilder()
        .setNonPersonalizedAd(nonPersonal).setAdContentClassification(o.optString("contentClassification","A")).build())
    }
    @JavascriptInterface fun setBanner(s: String) = runOnUiThread {
      if (s == "show") { banner.visibility = View.VISIBLE; banner.loadAd(AdParam.Builder().build()) }
      else { banner.visibility = View.GONE; banner.pause() }
    }
    @JavascriptInterface fun showInterstitial() = runOnUiThread {
      interstitial = InterstitialAd(this@MainActivity).apply {
        adId = "testb4znbuh3n2"               // ID ujian
        adListener = object : AdListener() { override fun onAdLoaded() { show(this@MainActivity) } }
        loadAd(AdParam.Builder().build())
      }
    }
    @JavascriptInterface fun purchase(id: String) = runOnUiThread {
      val req = PurchaseIntentReq().apply { productId = id; priceType = IapClient.PriceType.IN_APP_NONCONSUMABLE }
      Iap.getIapClient(this@MainActivity).createPurchaseIntent(req)
        .addOnSuccessListener { it.status.startResolutionForResult(this@MainActivity, 6666) }
        .addOnFailureListener { js("purchase", "{ok:false}") }
    }
    @JavascriptInterface fun restorePurchases(id: String, manual: Boolean) {
      val req = OwnedPurchasesReq().apply { priceType = IapClient.PriceType.IN_APP_NONCONSUMABLE }
      Iap.getIapClient(this@MainActivity).obtainOwnedPurchases(req)
        .addOnSuccessListener { r -> val owned = r.itemList?.contains(id) == true
          js("restore", "{owned:$owned,checked:true,manual:$manual}") }
    }
    @JavascriptInterface fun queryPrice(id: String) {
      val req = ProductInfoReq().apply { priceType = IapClient.PriceType.IN_APP_NONCONSUMABLE; productIds = listOf(id) }
      Iap.getIapClient(this@MainActivity).obtainProductInfo(req)
        .addOnSuccessListener { r -> r.productInfoList?.firstOrNull()?.let { js("price", "{price:'${it.price}'}") } }
    }
  }
  override fun onActivityResult(req: Int, res: Int, data: Intent?) {
    super.onActivityResult(req, res, data)
    if (req == 6666) {
      val r = Iap.getIapClient(this).parsePurchaseResultInfoFromIntent(data)
      when (r.returnCode) {
        OrderStatusCode.ORDER_STATE_SUCCESS, OrderStatusCode.ORDER_PRODUCT_OWNED -> js("purchase", "{ok:true}")
        OrderStatusCode.ORDER_STATE_CANCEL -> js("purchase", "{cancelled:true}")
        else -> js("purchase", "{ok:false}")
      }
    }
  }
}
```

Nota: untuk pengeluaran, sahkan tandatangan pembelian (`inAppPurchaseData` + `inAppDataSignature`) dengan kunci awam IAP anda.

## 6. Jawapan borang AppGallery (rujukan untuk app seterusnya)

**Version information**

| Ruangan | Jawapan |
|---|---|
| Country/Region | Selected: Malaysia |
| Open testing | No |
| Payment type | Free |
| In-app purchase items | Membership |
| Privacy policy URL / Data subject right URL | `privacy.html` (URL GitHub Pages) |
| Collect personal data | Yes (pengecam peranti untuk HUAWEI Ads sahaja) |
| Generative AI service | Not involved |
| Sign-in required | Tidak |
| Release time | Immediately once approved |

**Content rating questionnaire** (turutan bahagian)

| Bahagian | Jawapan |
|---|---|
| Violence, Fear, Sexuality, Strong language, Controlled substances | Semua No |
| Gambling / real money (S25 loteri, angpau, cabutan; S26 kasino; S27 ajar judi; S28 taruhan wang; S29 cabutan berbayar) | Semua No |
| Legal and ethical compliance | Semua No |
| Interactions among users | Semua No |
| S37 Akaun atau kumpul maklumat peribadi | No (data dalam peranti sahaja) |
| S38 Lokasi | No |
| S39 In-app purchases | Yes |
| S40 Internet tanpa had / pelayar / enjin carian | No |
| S41 (Finance) Kandungan pengurusan kewangan sahaja | Yes |
