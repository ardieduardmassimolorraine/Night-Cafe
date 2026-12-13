import os,re,shutil,glob
A='android/app/src/main'
pk=f'{A}/java/com/nightcafe/app'
os.makedirs(pk,exist_ok=True)
for f in glob.glob('native/java/*.java'): shutil.copy(f,pk)
shutil.copytree('native/res',f'{A}/res',dirs_exist_ok=True)
# icons
from PIL import Image
im=Image.open('native/icons/icon.png').convert('RGB')
for d,s in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    p=f'{A}/res/mipmap-{d}'; os.makedirs(p,exist_ok=True)
    r=im.resize((s,s),Image.LANCZOS)
    for n in ('ic_launcher.png','ic_launcher_round.png','ic_launcher_foreground.png'): r.save(f'{p}/{n}')
shutil.rmtree(f'{A}/res/mipmap-anydpi-v26',ignore_errors=True)
for f in glob.glob(f'{A}/res/drawable*/ic_launcher_background.xml'): os.remove(f)
# manifest
mp=f'{A}/AndroidManifest.xml'; m=open(mp,encoding='utf8').read()
perms='''
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />
    <uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />
'''
comp='''
        <service android:name=".PlayService" android:exported="false" android:foregroundServiceType="mediaPlayback" />
        <receiver android:name=".ControlReceiver" android:exported="false" />
        <receiver android:name=".PlayerWidget" android:exported="true" android:label="Night Café · Reproductor">
            <intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE" /></intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/widget_player_info" />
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
print('patched')
