# ربط تطبيق بالمثبت الموحّد

## تطبيق Electron

1. في `package.json`: حط `"executableName"` في `build.win` باسم لاتيني (`Lamha`, `Watr`, `NurElgonady`)
   عشان مسار ملف التشغيل يبقى ثابت في كل بيئات البناء.
2. في الـworkflow: استبدل `electron-builder --win nsis` بـ`electron-builder --win dir --x64`،
   وبعدها `7z a -t7z -mx=9 payload.7z .\dist\win-unpacked\*` (7z موجود على runners ويندوز).
3. نزّل `setup-toolkit.zip` من release `setup-v<ver>` بتاع ريبو `elgonady-setup`.
4. شغّل `ElgonadySetupBuilder.exe` بملف بيانات التطبيق والأيقونة.
5. ارفع الملف الناتج بس (مش محتاج portable، لأن «تشغيل من غير تثبيت» جوّه المثبت).

نموذج كامل: `samples/lamha/` (ملف البيانات + الـworkflow + `package.json` بعد التعديل).

## تطبيق .NET أو تطبيق مش بيتحزم بـelectron-builder

نفس الخطوات: اضغط مجلد البناء zip، وحط `entryPoint` باسم الـexe جوّه المجلد.
لو التطبيق ملف واحد بس (زي المتصفح)، zip فيه ملف واحد وخلاص.

## ملاحظات

- `installDirName` بالإنجليزي وثابت — هو اسم مجلد التثبيت ومفتاح الريجستري، وتغييره معناه
  التطبيق يبقى متثبت مرتين.
- `dataDir` هو مجلد بيانات المستخدم؛ بيتعرض وقت إلغاء التثبيت عشان المستخدم يقرر يمسحه ولا لأ.
- المتصفح بيزود `"browser": { "progId": "AlgonadyBrowser.html", "description": "..." }`
  و`"offerDefaultApps": true`.
