A='android-app/app/src/main/java/com/lumenchat/app/data/remote/'
def ed(p,a,c):
    s=open(p).read(); assert s.count(a)==1,(p,a); open(p,'w').write(s.replace(a,c))
ed(A+'CloudApp.kt','by lazy { FirebaseAuth.getInstance() }','by lazy { FirebaseAuth.getInstance().also { it.useEmulator("10.0.2.2", 9099) } }')
ed(A+'CloudApp.kt','FirebaseFirestore.getInstance(BuildConfig.FIRESTORE_DATABASE_ID)','FirebaseFirestore.getInstance(BuildConfig.FIRESTORE_DATABASE_ID).also { it.useEmulator("10.0.2.2", 8080) }')
ed('android-app/app/build.gradle.kts','Regex("https://[A-Za-z0-9.-]+")','Regex("https?://[A-Za-z0-9.:-]+")')
ed('android-app/app/src/main/AndroidManifest.xml','android:supportsRtl="true"','android:supportsRtl="true"\n        android:usesCleartextTraffic="true"')
ed('src/components/AppSignIn.tsx','  browserPopupRedirectResolver,\n','  browserPopupRedirectResolver,\n  connectAuthEmulator,\n')
ed('src/components/AppSignIn.tsx','const provider = new','connectAuthEmulator(auth, "http://localhost:9099", { disableWarnings: true });\nconst provider = new')
