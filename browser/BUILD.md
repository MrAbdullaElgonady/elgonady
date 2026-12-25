# بناء متصفح الجنيدي (ويندوز)

```
dotnet publish -c Release -r win-x64 --self-contained true \
  -p:PublishSingleFile=true -p:IncludeNativeLibrariesForSelfExtract=true \
  -p:EnableCompressionInSingleFile=true -p:EnableWindowsTargeting=true -o out
```

الناتج: `out/AlgonadyBrowser-Test.exe` — ملف واحد، self-contained، مش محتاج .NET على الجهاز.

**اسم الملف مقصود يكون `AlgonadyBrowser-Test.exe`** — أي بناء تجريبي لازم يطلع باسم مختلف عن أي إصدار رسمي.

النسخة التجريبية 0.2.0 منشورة على:
https://github.com/MrAbdullaElgonady/elgonady/releases/tag/browser-v0.2.0-test-1
