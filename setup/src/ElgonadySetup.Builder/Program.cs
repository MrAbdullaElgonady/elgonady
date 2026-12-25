using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Text;
using System.Text.Json;

namespace ElgonadySetup.Builder
{
    /// <summary>بياخد قالب المثبت + محتوى التطبيق + بياناته، ويطلع مثبت واحد جاهز.</summary>
    internal static class Program
    {
        static int Main(string[] args)
        {
            try
            {
                var template = Arg(args, "--template");
                var payload = Arg(args, "--payload");
                var configPath = Arg(args, "--config");
                var iconPath = Arg(args, "--icon");
                var outPath = Arg(args, "--out");

                if (template == null || payload == null || configPath == null || outPath == null)
                {
                    Console.Error.WriteLine("الاستخدام: ElgonadySetupBuilder --template Setup.exe --payload app.zip --config app.json --out App-Setup.exe [--icon app.ico]");
                    return 2;
                }

                foreach (var f in new[] { template, payload, configPath })
                    if (!File.Exists(f)) { Console.Error.WriteLine("مش لاقي الملف: " + f); return 2; }

                var configJson = File.ReadAllText(configPath);
                var cfg = JsonSerializer.Deserialize<Dictionary<string, JsonElement>>(configJson);
                foreach (var key in new[] { "id", "name", "version", "installDirName", "entryPoint" })
                {
                    if (!cfg.ContainsKey(key) || string.IsNullOrWhiteSpace(cfg[key].ToString()))
                    {
                        Console.Error.WriteLine("ناقص في بيانات التطبيق: " + key);
                        return 2;
                    }
                }

                var entryPoint = cfg["entryPoint"].ToString();
                var name = cfg["name"].ToString();
                var version = cfg["version"].ToString();

                if (!HasEntry(payload, entryPoint))
                {
                    Console.Error.WriteLine("محتوى التطبيق مفيهوش ملف التشغيل: " + entryPoint);
                    return 2;
                }

                byte[] iconBytes;
                if (iconPath != null && File.Exists(iconPath))
                {
                    iconBytes = iconPath.EndsWith(".png", StringComparison.OrdinalIgnoreCase)
                        ? IcoWriter.FromPng(iconPath)
                        : File.ReadAllBytes(iconPath);
                    var biggest = IcoWriter.LargestFrame(iconBytes);
                    if (biggest < 256)
                        Console.Error.WriteLine("تنبيه: أكبر مقاس في الأيقونة " + biggest + "×" + biggest +
                            " — المثبت بيرسمها على ٤٨ بكسل، فالأفضل أيقونة فيها ٢٥٦×٢٥٦.");
                }
                else
                {
                    iconBytes = IcoFromPayload(payload, entryPoint);
                    if (iconBytes != null)
                        Console.Error.WriteLine("تنبيه: مفيش --icon، فالأيقونة اتاخدت من ملف التطبيق (دقة أقل).");
                }

                var configBytes = new UTF8Encoding(false).GetBytes(configJson);

                using (var output = File.Create(outPath))
                {
                    using (var t = File.OpenRead(template)) t.CopyTo(output);

                    long payloadOffset = output.Position;
                    using (var p = File.OpenRead(payload)) p.CopyTo(output);
                    long payloadLength = output.Position - payloadOffset;

                    long iconOffset = output.Position;
                    long iconLength = 0;
                    if (iconBytes != null)
                    {
                        output.Write(iconBytes, 0, iconBytes.Length);
                        iconLength = iconBytes.Length;
                    }

                    long configOffset = output.Position;
                    output.Write(configBytes, 0, configBytes.Length);
                    long configLength = configBytes.Length;

                    var footer = new byte[57];
                    Encoding.ASCII.GetBytes("ELGNSETUP").CopyTo(footer, 0); // ٩ بايت، والحقل اللي بعده عند ٩
                    BitConverter.GetBytes(payloadOffset).CopyTo(footer, 9);
                    BitConverter.GetBytes(payloadLength).CopyTo(footer, 17);
                    BitConverter.GetBytes(iconOffset).CopyTo(footer, 25);
                    BitConverter.GetBytes(iconLength).CopyTo(footer, 33);
                    BitConverter.GetBytes(configOffset).CopyTo(footer, 41);
                    BitConverter.GetBytes(configLength).CopyTo(footer, 49);
                    output.Write(footer, 0, footer.Length);
                }

                if (!VerifyContainer(outPath, name, version)) return 3;

                var size = new FileInfo(outPath).Length;
                Console.WriteLine("تم: " + outPath);
                Console.WriteLine("  التطبيق: " + name + " " + version);
                Console.WriteLine("  الحجم: " + size.ToString("N0") + " بايت (" + (size / 1024.0 / 1024.0).ToString("N1") + " ميجا)");
                return 0;
            }
            catch (Exception ex)
            {
                Console.Error.WriteLine("فشل: " + ex.Message);
                return 1;
            }
        }


        static bool VerifyContainer(string outPath, string expectedName, string expectedVersion)
        {
            try
            {
                using (var fs = File.OpenRead(outPath))
                {
                    if (fs.Length < 59) { Console.Error.WriteLine("verify: file too small"); return false; }
                    fs.Seek(-57, SeekOrigin.End);
                    var buf = new byte[57];
                    int read = 0;
                    while (read < 57)
                    {
                        int n = fs.Read(buf, read, 57 - read);
                        if (n <= 0) { Console.Error.WriteLine("verify: footer short read"); return false; }
                        read += n;
                    }
                    var magic = Encoding.ASCII.GetString(buf, 0, 9);
                    if (magic != "ELGNSETUP") { Console.Error.WriteLine("verify: magic=" + magic); return false; }
                    long cfgOff = BitConverter.ToInt64(buf, 41);
                    long cfgLen = BitConverter.ToInt64(buf, 49);
                    if (cfgOff <= 0 || cfgLen <= 0 || cfgOff + cfgLen > fs.Length)
                    {
                        Console.Error.WriteLine("verify: bad config range " + cfgOff + "+" + cfgLen);
                        return false;
                    }
                    fs.Seek(cfgOff, SeekOrigin.Begin);
                    var json = new byte[cfgLen];
                    read = 0;
                    while (read < json.Length)
                    {
                        int n = fs.Read(json, read, json.Length - read);
                        if (n <= 0) break;
                        read += n;
                    }
                    var doc = System.Text.Json.JsonDocument.Parse(json);
                    var name = doc.RootElement.GetProperty("name").GetString();
                    var version = doc.RootElement.GetProperty("version").GetString();
                    var entry = doc.RootElement.GetProperty("entryPoint").GetString();
                    Console.WriteLine("verify: name=" + name + " version=" + version + " entry=" + entry +
                                      " config=" + cfgOff + "+" + cfgLen);
                    if (name != expectedName || version != expectedVersion)
                    {
                        Console.Error.WriteLine("verify: config does not match what was built");
                        return false;
                    }
                    return true;
                }
            }
            catch (Exception ex)
            {
                Console.Error.WriteLine("verify: " + ex.Message);
                return false;
            }
        }

        static string Arg(string[] args, string flag)
        {
            for (int i = 0; i < args.Length; i++)
            {
                if (string.Equals(args[i], flag, StringComparison.OrdinalIgnoreCase))
                    return i + 1 < args.Length ? args[i + 1] : null;
                if (args[i].StartsWith(flag + "=", StringComparison.OrdinalIgnoreCase))
                    return args[i].Substring(flag.Length + 1);
            }
            return null;
        }

        static bool IsSevenZip(string path)
        {
            using (var fs = File.OpenRead(path))
            {
                var buf = new byte[6];
                if (fs.Read(buf, 0, 6) < 6) return false;
                return buf[0] == 0x37 && buf[1] == 0x7A && buf[2] == 0xBC && buf[3] == 0xAF && buf[4] == 0x27 && buf[5] == 0x1C;
            }
        }

        static string Normalize(string key)
        {
            return key.Replace('\\', '/').TrimStart('/');
        }

        static bool HasEntry(string payload, string entryPoint)
        {
            var want = Normalize(entryPoint);
            if (IsSevenZip(payload))
            {
                using (var archive = SharpCompress.Archives.SevenZip.SevenZipArchive.Open(payload))
                    return archive.Entries.Any(e => !e.IsDirectory && Normalize(e.Key) == want);
            }
            using (var zip = ZipFile.OpenRead(payload))
                return zip.GetEntry(entryPoint) != null;
        }

        static void ExtractEntry(string payload, string entryPoint, string destination)
        {
            var want = Normalize(entryPoint);
            if (IsSevenZip(payload))
            {
                using (var archive = SharpCompress.Archives.SevenZip.SevenZipArchive.Open(payload))
                {
                    var entry = archive.Entries.FirstOrDefault(e => !e.IsDirectory && Normalize(e.Key) == want);
                    if (entry == null) return;
                    using (var input = entry.OpenEntryStream())
                    using (var output = File.Create(destination))
                        input.CopyTo(output);
                }
                return;
            }
            using (var zip = ZipFile.OpenRead(payload))
            {
                var entry = zip.GetEntry(entryPoint);
                if (entry != null) entry.ExtractToFile(destination, true);
            }
        }

        static byte[] IcoFromPayload(string payload, string entryPoint)
        {
            var temp = Path.Combine(Path.GetTempPath(), "elgicon-" + Guid.NewGuid().ToString("N") + ".exe");
            try
            {
                ExtractEntry(payload, entryPoint, temp);
                if (!File.Exists(temp)) return null;
                using (var icon = Icon.ExtractAssociatedIcon(temp))
                {
                    if (icon == null) return null;
                    using (var ms = new MemoryStream())
                    {
                        icon.Save(ms);
                        return ms.ToArray();
                    }
                }
            }
            catch { return null; }
            finally { try { File.Delete(temp); } catch { } }
        }
    }

    /// <summary>يحوّل PNG لأيقونة ويندوز بعدة مقاسات.</summary>
    internal static class IcoWriter
    {
        /// <summary>أكبر مقاس موجود جوه ملف .ico (بالبكسل)، أو 0 لو الملف مش ico.</summary>
        public static int LargestFrame(byte[] ico)
        {
            try
            {
                if (ico == null || ico.Length < 6) return 0;
                if (BitConverter.ToUInt16(ico, 0) != 0 || BitConverter.ToUInt16(ico, 2) != 1) return 0;
                int count = BitConverter.ToUInt16(ico, 4);
                int biggest = 0;
                for (int i = 0; i < count; i++)
                {
                    int at = 6 + 16 * i;
                    if (at + 2 > ico.Length) break;
                    int w = ico[at] == 0 ? 256 : ico[at];
                    int h = ico[at + 1] == 0 ? 256 : ico[at + 1];
                    var m = Math.Min(w, h);
                    if (m > biggest) biggest = m;
                }
                return biggest;
            }
            catch { return 0; }
        }

        public static byte[] FromPng(string pngPath)
        {
            var sizes = new[] { 16, 24, 32, 48, 64, 128, 256 };
            var images = new List<(int size, byte[] data)>();
            using (var src = Image.FromFile(pngPath))
            {
                foreach (var s in sizes)
                {
                    using (var bmp = new Bitmap(s, s, PixelFormat.Format32bppArgb))
                    {
                        using (var g = Graphics.FromImage(bmp))
                        {
                            g.InterpolationMode = System.Drawing.Drawing2D.InterpolationMode.HighQualityBicubic;
                            g.PixelOffsetMode = System.Drawing.Drawing2D.PixelOffsetMode.HighQuality;
                            g.SmoothingMode = System.Drawing.Drawing2D.SmoothingMode.HighQuality;
                            g.DrawImage(src, 0, 0, s, s);
                        }
                        using (var ms = new MemoryStream())
                        {
                            bmp.Save(ms, ImageFormat.Png);
                            images.Add((s, ms.ToArray()));
                        }
                    }
                }
            }

            using (var outMs = new MemoryStream())
            using (var w = new BinaryWriter(outMs))
            {
                w.Write((ushort)0);
                w.Write((ushort)1);
                w.Write((ushort)images.Count);
                int offset = 6 + 16 * images.Count;
                foreach (var img in images)
                {
                    w.Write((byte)(img.size >= 256 ? 0 : img.size));
                    w.Write((byte)(img.size >= 256 ? 0 : img.size));
                    w.Write((byte)0);
                    w.Write((byte)0);
                    w.Write((ushort)1);
                    w.Write((ushort)32);
                    w.Write(img.data.Length);
                    w.Write(offset);
                    offset += img.data.Length;
                }
                foreach (var img in images) w.Write(img.data);
                w.Flush();
                return outMs.ToArray();
            }
        }
    }
}
