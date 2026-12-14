import os,re,shutil,glob
A='android/app/src/main'
pk=f'{A}/java/com/nightcafe/app'
os.makedirs(pk,exist_ok=True)
for f in glob.glob('native/java/*.java'): shutil.copy(f,pk)
shutil.copytree('native/res',f'{A}/res',dirs_exist_ok=True)
# icons
from PIL import Image
im=Image.open('native/icons/icon.png').convert('RGB')
fg=Image.open('native/icons/fg.png').convert('RGBA')
for d,s,fs in [('mdpi',48,108),('hdpi',72,162),('xhdpi',96,216),('xxhdpi',144,324),('xxxhdpi',192,432)]:
    p=f'{A}/res/mipmap-{d}'; os.makedirs(p,exist_ok=True)
    r=im.resize((s,s),Image.LANCZOS)
    for n in ('ic_launcher.png','ic_launcher_round.png'): r.save(f'{p}/{n}')
    fg.resize((fs,fs),Image.LANCZOS).save(f'{p}/ic_launcher_foreground.png')
os.makedirs(f'{A}/res/mipmap-anydpi-v26',exist_ok=True)
for n in ('ic_launcher','ic_launcher_round'):
    open(f'{A}/res/mipmap-anydpi-v26/{n}.xml','w').write('<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android"><background android:drawable="@color/nc_bg"/><foreground android:drawable="@mipmap/ic_launcher_foreground"/></adaptive-icon>')
os.makedirs(f'{A}/res/drawable-nodpi',exist_ok=True)
fg.resize((640,640),Image.LANCZOS).save(f'{A}/res/drawable-nodpi/splash_icon.png')
for f in glob.glob(f'{A}/res/drawable*/ic_launcher_background.xml'): os.remove(f)
for f in glob.glob(f'{A}/res/drawable*/ic_launcher_foreground.xml'): os.remove(f)
# manifest
mp=f'{A}/AndroidManifest.xml'; m=open(mp,encoding='utf8').read()
perms='''
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />
    <uses-permission android:name="android.permission.READ_MEDIA_AUDIO" />
    <uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" android:maxSdkVersion="32" />
    <uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />
'''
comp='''
        <activity android:name=".CmdActivity" android:theme="@android:style/Theme.Translucent.NoTitleBar" android:excludeFromRecents="true" android:taskAffinity="" android:exported="false" />
        <service android:name=".PlayService" android:exported="false" android:foregroundServiceType="mediaPlayback" />
        <receiver android:name=".ControlReceiver" android:exported="false" />
        <receiver android:name=".PlayerWidget" android:exported="true" android:label="Night Café · Reproductor">
            <intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE" /></intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/widget_player_info" />
        </receiver>
        <receiver android:name=".MiniWidget" android:exported="true" android:label="Night Café · Mini">
            <intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE" /></intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/widget_mini_info" />
        </receiver>
        <receiver android:name=".SleepWidget" android:exported="true" android:label="Night Café · Dormir">
            <intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE" /></intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/widget_sleep_info" />
        </receiver>
        <receiver android:name=".PresetWidget" android:exported="true" android:label="Night Café · Mezclas">
            <intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE" /></intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/widget_presets_info" />
        </receiver>
'''
link='''
            <intent-filter>
                <action android:name="android.intent.action.VIEW" />
                <category android:name="android.intent.category.DEFAULT" />
                <category android:name="android.intent.category.BROWSABLE" />
                <data android:scheme="nightcafe" />
            </intent-filter>
'''
assert '</activity>' in m and '</application>' in m
m=m.replace('</activity>',link+'        </activity>',1).replace('</application>',comp+'    </application>',1).replace('</manifest>',perms+'</manifest>',1)
m=m.replace('<application','<application android:largeHeap="true"',1) if 'largeHeap' not in m else m
open(mp,'w',encoding='utf8').write(m)
# portrait-friendly + keep screen content; strings
sp=f'{A}/res/values/strings.xml'
if os.path.exists(sp):
    s=open(sp,encoding='utf8').read(); s=re.sub(r'(<string name="app_name">)[^<]*',r'\1Night Café',s); s=re.sub(r'(<string name="title_activity_main">)[^<]*',r'\1Night Café',s); open(sp,'w',encoding='utf8').write(s)
# store big audio assets uncompressed so the WebView can stream and seek them; more build memory
bp=f'android/app/build.gradle'; b=open(bp,encoding='utf8').read()
if 'noCompress' not in b:
    b=re.sub(r'android\s*\{','android {\n    aaptOptions { noCompress "ogg","mp3","m4a","flac","opus","wav" }',b,count=1); open(bp,'w',encoding='utf8').write(b)
gp='android/gradle.properties'; g=open(gp).read()
g=re.sub(r'org.gradle.jvmargs=.*\n','',g)+'\norg.gradle.jvmargs=-Xmx3g -Dfile.encoding=UTF-8\n'; open(gp,'w').write(g)
# dark status/navigation bars and a dark splash with the app icon
st=f'{A}/res/values/styles.xml'
if os.path.exists(st):
    t=open(st,encoding='utf8').read()
    t=re.sub(r'(<style name="AppTheme.NoActionBar"[^>]*>)',r'\1\n        <item name="android:statusBarColor">#050a1f</item>\n        <item name="android:navigationBarColor">#050a1f</item>\n        <item name="android:windowLightStatusBar">false</item>',t,count=1)
    open(st,'w',encoding='utf8').write(t)
if os.path.exists(st):
    t=open(st,encoding='utf8').read()
    t=re.sub(r'<style name="AppTheme.NoActionBarLaunch".*?</style>','<style name="AppTheme.NoActionBarLaunch" parent="Theme.SplashScreen">\n        <item name="windowSplashScreenBackground">#050a1f</item>\n        <item name="windowSplashScreenAnimatedIcon">@drawable/splash_icon</item>\n        <item name="postSplashScreenTheme">@style/AppTheme.NoActionBar</item>\n    </style>',t,flags=re.S)
    open(st,'w',encoding='utf8').write(t)
for f in glob.glob(f'{A}/res/drawable*/splash.png'):
    try:
        w,h2=Image.open(f).size; Image.new('RGB',(w,h2),(5,10,31)).save(f)
    except Exception as e: print('splash',f,e)
print('patched')
