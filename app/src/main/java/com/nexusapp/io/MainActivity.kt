package com.nexusapp.io

import android.app.*
import android.app.admin.DevicePolicyManager
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.net.http.SslError
import android.os.*
import android.provider.Settings
import android.view.*
import android.webkit.*
import android.widget.*
import android.app.DownloadManager
import android.os.Environment

/** Gerado pelo Nexus Build. Revise políticas e permissões antes de publicar. */
class MainActivity : Activity() {
    private lateinit var root: FrameLayout
    private lateinit var body: LinearLayout
    private lateinit var toolbar: LinearLayout
    private var webView: WebView? = null
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var pendingWeb: PermissionRequest? = null
    private var pendingResources: Array<String> = emptyArray()
    private var pendingGeo: GeolocationPermissions.Callback? = null
    private var pendingGeoOrigin: String? = null
    private var serviceRunning=false
    private var pendingServiceData: Intent?=null
    private var pendingServiceResult=Activity.RESULT_CANCELED
    private val START_URL="https://nexusbuildapp.kubonexuz.workers.dev"
    private val TRUSTED_HOSTS: Set<String> = setOf("nexusbuildapp.kubonexuz.workers.dev")
    private val CONFIGURED: Set<String> = setOf("android.permission.INTERNET","android.permission.FOREGROUND_SERVICE","android.permission.FOREGROUND_SERVICE_MEDIA_PROCESSING","android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED","android.permission.POST_NOTIFICATIONS")
    private val RUNTIME: Array<String> = mutableListOf<String>().apply { if(Build.VERSION.SDK_INT>=33) add("android.permission.POST_NOTIFICATIONS") }.toTypedArray()
    private val SPECIAL_ITEMS: List<Pair<String,Intent>> = listOf()
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState)
        window.statusBarColor=Color.parseColor("#090b12");window.navigationBarColor=Color.parseColor("#090b12")
        
        root=FrameLayout(this);body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(Color.parseColor("#090b12"))};toolbar=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(7),dp(3),dp(7),dp(3))}
        val browser = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportZoom(false)
            settings.builtInZoomControls = false
            settings.displayZoomControls = false
            if (true && Build.VERSION.SDK_INT >= 26) WebView.enableSafeBrowsing(this@MainActivity, null)
            settings.mixedContentMode = if (false) WebSettings.MIXED_CONTENT_ALWAYS_ALLOW else WebSettings.MIXED_CONTENT_NEVER_ALLOW
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun onPageCommitVisible(view: WebView?, url: String?) { hideSplash() }
                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) { if (request?.isForMainFrame == true) hideSplash() }
                override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) { handler?.cancel() }
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val uri=request?.url ?: return false
                    if ((uri.scheme=="https" || uri.scheme=="http") && TRUSTED_HOSTS.contains(uri.host?.lowercase())) return false
                    if (true) { try { startActivity(Intent(Intent.ACTION_VIEW, uri)) } catch (_: Exception) {} }
                    return true
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(view: WebView?, callback: ValueCallback<Array<Uri>>?, params: FileChooserParams?): Boolean {
                    if (!true) { callback?.onReceiveValue(null); return false }
                    fileCallback?.onReceiveValue(null); fileCallback=callback
                    return try { startActivityForResult(params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).setType("*/*"), FILE_REQUEST); true } catch (_: Exception) { fileCallback=null; false }
                }
                override fun onPermissionRequest(request: PermissionRequest) { runOnUiThread {
                    val needs=mutableListOf<String>()
                    if (request.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) needs.add("android.permission.CAMERA")
                    if (request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) needs.add("android.permission.RECORD_AUDIO")
                    val allowed=request.resources.filter { (it==PermissionRequest.RESOURCE_VIDEO_CAPTURE && CONFIGURED.contains("android.permission.CAMERA")) || (it==PermissionRequest.RESOURCE_AUDIO_CAPTURE && CONFIGURED.contains("android.permission.RECORD_AUDIO")) }.toTypedArray()
                    if (allowed.isEmpty() || allowed.size!=request.resources.size) { request.deny(); return@runOnUiThread }
                    val missing=needs.filter { checkSelfPermission(it)!=PackageManager.PERMISSION_GRANTED }
                    if (missing.isEmpty()) request.grant(allowed) else { pendingWeb=request; pendingResources=allowed; requestPermissions(missing.toTypedArray(), WEB_PERMISSION) }
                } }
                override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
                    val host=runCatching { Uri.parse(origin ?: "").host?.lowercase() }.getOrNull()
                    if (host==null || !TRUSTED_HOSTS.contains(host)) { callback?.invoke(origin,false,false); return }
                    val loc=listOf("android.permission.ACCESS_FINE_LOCATION","android.permission.ACCESS_COARSE_LOCATION").filter { CONFIGURED.contains(it) }
                    if (loc.isEmpty()) { callback?.invoke(origin,false,false); return }
                    val missing=loc.filter { checkSelfPermission(it)!=PackageManager.PERMISSION_GRANTED }
                    if (missing.isEmpty()) callback?.invoke(origin,true,false) else { pendingGeo=callback; pendingGeoOrigin=origin; requestPermissions(missing.toTypedArray(), GEO_PERMISSION) }
                }
            }
            setDownloadListener { url,userAgent,contentDisposition,mimeType,_ -> if (true) try {
                val filename=URLUtil.guessFileName(url,contentDisposition,mimeType); val req=DownloadManager.Request(Uri.parse(url)).setMimeType(mimeType).setTitle(filename).setDescription("Baixando arquivo").setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED).setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,filename)
                req.addRequestHeader("User-Agent",userAgent); CookieManager.getInstance().getCookie(url)?.let { req.addRequestHeader("Cookie",it) }; (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
            } catch (_: Exception) { Toast.makeText(this@MainActivity,"Falha no download",Toast.LENGTH_SHORT).show() } }
        }
        webView=browser; browser.loadUrl(START_URL); body.addView(browser,LinearLayout.LayoutParams(-1,0,1f))
        addButton(toolbar,"Permissões") { showPermissions() }
        addButton(toolbar,"Serviço") { toggleService() }
        if(toolbar.childCount>0)body.addView(toolbar,LinearLayout.LayoutParams(-1,dp(48)));root.addView(body);setContentView(root);showSplash()
        
    }
    private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
    private fun addButton(parent:LinearLayout,label:String,action:()->Unit){val b=Button(this).apply{text=label;textSize=10f;minHeight=dp(38);setOnClickListener{action()}};parent.addView(b,LinearLayout.LayoutParams(0,dp(44),1f))}
    private fun showSplash(){val image=ImageView(this).apply{setImageDrawable(getDrawable(R.drawable.splash_screen));scaleType=ImageView.ScaleType.CENTER_CROP;tag="forge_splash"};root.addView(image,FrameLayout.LayoutParams(-1,-1));Handler(Looper.getMainLooper()).postDelayed({hideSplash()},6500)}
    private fun hideSplash(){root.findViewWithTag<View>("forge_splash")?.let{root.removeView(it)}}
    private fun showPermissions(){val missing=RUNTIME.filter{Build.VERSION.SDK_INT>=23 && checkSelfPermission(it)!=PackageManager.PERMISSION_GRANTED};val labels=mutableListOf<String>();if(missing.isNotEmpty())labels.add("Solicitar permissões (${missing.size})");SPECIAL_ITEMS.forEach{labels.add(it.first)};if(labels.isEmpty()){Toast.makeText(this,"Nenhuma permissão pendente",Toast.LENGTH_SHORT).show();return};AlertDialog.Builder(this).setTitle("Permissões e acessos").setItems(labels.toTypedArray()){_,i->if(missing.isNotEmpty()&&i==0)requestPermissions(missing.toTypedArray(),PERMISSION_CENTER)else{val x=i-(if(missing.isNotEmpty())1 else 0);if(x in SPECIAL_ITEMS.indices)try{startActivity(SPECIAL_ITEMS[x].second)}catch(_:Exception){}}}.setNegativeButton("Fechar",null).show()}
    private fun toggleService(){if(Build.VERSION.SDK_INT<35){Toast.makeText(this,"Este tipo de serviço exige Android 35 ou superior",Toast.LENGTH_LONG).show();return};if(serviceRunning){stopService(Intent(this,KeepAliveService::class.java));serviceRunning=false;return};startServiceNow(null,Activity.RESULT_CANCELED)}
    private fun startServiceNow(data:Intent?,result:Int){val needed: Array<String> = mutableListOf<String>().apply {  }.toTypedArray();val missing=needed.distinct().filter{checkSelfPermission(it)!=PackageManager.PERMISSION_GRANTED};if(missing.isNotEmpty()){pendingServiceData=data;pendingServiceResult=result;requestPermissions(missing.toTypedArray(),SERVICE_PERMISSION);return};val intent=Intent(this,KeepAliveService::class.java);if(data!=null){intent.putExtra("projectionResult",result);intent.putExtra("projectionData",data)};try{if(Build.VERSION.SDK_INT>=26)startForegroundService(intent)else startService(intent);serviceRunning=true}catch(e:Exception){Toast.makeText(this,"O Android não permitiu iniciar o serviço",Toast.LENGTH_LONG).show()}}
    @Suppress("DEPRECATION") override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,results:IntArray){super.onRequestPermissionsResult(requestCode,permissions,results);if(requestCode==WEB_PERMISSION){val ok=results.isNotEmpty()&&results.all{it==PackageManager.PERMISSION_GRANTED};pendingWeb?.let{if(ok)it.grant(pendingResources)else it.deny()};pendingWeb=null;pendingResources= emptyArray()};if(requestCode==GEO_PERMISSION){val ok=results.any{it==PackageManager.PERMISSION_GRANTED};pendingGeo?.invoke(pendingGeoOrigin,ok,false);pendingGeo=null;pendingGeoOrigin=null};if(requestCode==PERMISSION_CENTER)Toast.makeText(this,"Permissões atualizadas",Toast.LENGTH_SHORT).show();if(requestCode==SERVICE_PERMISSION){val ok=results.isNotEmpty()&&results.all{it==PackageManager.PERMISSION_GRANTED};if(ok)startServiceNow(pendingServiceData,pendingServiceResult)else Toast.makeText(this,"Permissões necessárias não concedidas",Toast.LENGTH_SHORT).show();pendingServiceData=null;pendingServiceResult=Activity.RESULT_CANCELED}}
    @Suppress("DEPRECATION") override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);if(requestCode==FILE_REQUEST){val uris=if(resultCode==Activity.RESULT_OK&&data!=null)WebChromeClient.FileChooserParams.parseResult(resultCode,data)else null;fileCallback?.onReceiveValue(uris);fileCallback=null};if(requestCode==MEDIA_REQUEST&&resultCode==Activity.RESULT_OK&&data!=null)startServiceNow(data,resultCode)}
    @Deprecated("Deprecated by Android") override fun onBackPressed(){val w=webView;if(w!=null&&w.canGoBack())w.goBack()else super.onBackPressed()}
    override fun onDestroy(){webView?.destroy();super.onDestroy()}
    companion object{private const val WEB_PERMISSION=7101;private const val GEO_PERMISSION=7102;private const val PERMISSION_CENTER=7103;private const val FILE_REQUEST=7104;private const val MEDIA_REQUEST=7105;private const val SERVICE_PERMISSION=7106}
}