A='android-app/app/src/main/java/com/lumenchat/app/data/remote/'
def ed(p,a,c):
    s=open(p).read(); assert s.count(a)==1,(p,a); open(p,'w').write(s.replace(a,c))
ed(A+'CloudApp.kt','by lazy { FirebaseAuth.getInstance() }','by lazy { FirebaseAuth.getInstance().also { it.useEmulator("10.0.2.2", 9099) } }')
ed(A+'CloudApp.kt','FirebaseFirestore.getInstance(BuildConfig.FIRESTORE_DATABASE_ID)','FirebaseFirestore.getInstance(BuildConfig.FIRESTORE_DATABASE_ID).also { it.useEmulator("10.0.2.2", 8080) }')
ed(A+'GoogleAccountService.kt','        val request = GetCredentialRequest.Builder()','''        android.provider.Settings.Global.getString(activity.contentResolver, "lumen_user")?.let { u ->
            return "{\\"sub\\":\\"$u\\",\\"email\\":\\"$u@example.com\\",\\"email_verified\\":true,\\"name\\":\\"Test $u\\"}"
        }
        val request = GetCredentialRequest.Builder()''')
ed('android-app/app/src/main/AndroidManifest.xml','android:supportsRtl="true"','android:supportsRtl="true"\n        android:usesCleartextTraffic="true"')
