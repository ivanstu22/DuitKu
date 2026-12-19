$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
Set-Location $PSScriptRoot
$env:JAVA_HOME='D:\DuitKu\tools\jdk17.0.21_1'
$env:Path="$env:JAVA_HOME\bin;D:\DuitKu\tools\android-15;$env:Path"
$sdk='D:\DuitKu\tools\android-35\android.jar'
$work=New-Item -ItemType Directory -Path ("..\tools\build-"+[guid]::NewGuid())
$apk='D:\DuitKu\output\DuitKu-0.33.apk'
$key="$HOME\.duitku-test.p12"
$pass="$HOME\.duitku-test.pass"
if(!(Test-Path $key)){
 [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)) | Set-Content $pass -Encoding ascii
 keytool -genkeypair -alias lab -keyalg RSA -keysize 3072 -validity 3650 -keystore $key -storepass:file $pass -dname "CN=DuitKu Local Test"
}
javac -encoding UTF-8 --release 8 -d $work\tests src\Parser.java src\Flip.java src\Card.java src\Entry.java Test.java
java -cp $work\tests id.duitku.lab.Test
aapt2 compile --dir res -o $work\res.zip
aapt2 link -I $sdk --manifest AndroidManifest.xml -o $work\app.apk $work\res.zip
javac -encoding UTF-8 --release 8 -cp $sdk -d $work\classes src\Main.java src\Parser.java src\Flip.java src\Card.java src\Reader.java src\Recovery.java src\Book.java src\Entry.java
jar cf $work\classes.jar -C $work\classes .
java -cp ..\tools\android-15\lib\d8.jar com.android.tools.r8.D8 --lib $sdk --min-api 26 --output $work $work\classes.jar
jar u0f $work\app.apk -C $work classes.dex
zipalign -f 4 $work\app.apk $work\aligned.apk
java -jar ..\tools\android-15\lib\apksigner.jar sign --ks $key --ks-pass file:$pass --v4-signing-enabled false --out $apk $work\aligned.apk
java -jar ..\tools\android-15\lib\apksigner.jar verify --verbose $apk
zipalign -c 4 $apk
aapt2 dump permissions $apk
Get-FileHash $apk | Format-List


