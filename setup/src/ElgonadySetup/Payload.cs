using System;
using System.IO;
using System.IO.Compression;
using System.Linq;
using SharpCompress.Archives.SevenZip;

namespace ElgonadySetup
{
    /// <summary>قراءة محتوى التطبيق المدمج في نهاية المثبت (zip أو 7z).</summary>
    public static class Payload
    {
        static readonly byte[] SevenZipMagic = { 0x37, 0x7A, 0xBC, 0xAF, 0x27, 0x1C };

        public static bool IsSevenZip(Stream s)
        {
            var pos = s.Position;
            var buf = new byte[SevenZipMagic.Length];
            int read = s.Read(buf, 0, buf.Length);
            s.Seek(pos, SeekOrigin.Begin);
            if (read < buf.Length) return false;
            for (int i = 0; i < buf.Length; i++) if (buf[i] != SevenZipMagic[i]) return false;
            return true;
        }

        public static void ExtractTo(SetupConfig cfg, string targetDir, Action<int> progress)
        {
            using (var file = File.OpenRead(cfg.SelfPath))
            using (var sub = new SubStream(file, cfg.PayloadOffset, cfg.PayloadLength))
            {
                if (IsSevenZip(sub)) ExtractSevenZip(sub, targetDir, progress);
                else ExtractZip(sub, targetDir, progress);
            }
        }

        static void ExtractZip(Stream stream, string targetDir, Action<int> progress)
        {
            using (var zip = new ZipArchive(stream, ZipArchiveMode.Read, true))
            {
                int total = Math.Max(1, zip.Entries.Count);
                int done = 0;
                foreach (var entry in zip.Entries)
                {
                    var rel = entry.FullName.Replace('\\', '/').TrimStart('/');
                    if (string.IsNullOrEmpty(rel)) { done++; continue; }
                    var dest = SafeJoin(targetDir, rel);
                    if (rel.EndsWith("/")) Directory.CreateDirectory(dest);
                    else
                    {
                        Directory.CreateDirectory(Path.GetDirectoryName(dest));
                        entry.ExtractToFile(dest, true);
                    }
                    done++;
                    Report(progress, done, total);
                }
                if (progress != null) progress(100);
            }
        }

        static void ExtractSevenZip(Stream stream, string targetDir, Action<int> progress)
        {
            using (var archive = SevenZipArchive.Open(stream))
            {
                var entries = archive.Entries.Where(e => !e.IsDirectory).ToList();
                int total = Math.Max(1, entries.Count);
                int done = 0;
                foreach (var entry in entries)
                {
                    var rel = entry.Key.Replace('\\', '/').TrimStart('/');
                    if (string.IsNullOrEmpty(rel)) { done++; continue; }
                    var dest = SafeJoin(targetDir, rel);
                    Directory.CreateDirectory(Path.GetDirectoryName(dest));
                    using (var input = entry.OpenEntryStream())
                    using (var output = File.Create(dest))
                        input.CopyTo(output);
                    done++;
                    Report(progress, done, total);
                }
                if (progress != null) progress(100);
            }
        }

        static void Report(Action<int> progress, int done, int total)
        {
            if (progress != null && (done % 8 == 0 || done == total))
                progress((int)Math.Round(done * 100.0 / total));
        }

        static string SafeJoin(string targetDir, string relative)
        {
            var root = Path.GetFullPath(targetDir);
            var dest = Path.GetFullPath(Path.Combine(root, relative.Replace('/', Path.DirectorySeparatorChar)));
            if (!dest.StartsWith(root, StringComparison.OrdinalIgnoreCase))
                throw new IOException("مسار غير مسموح في المحتوى: " + relative);
            return dest;
        }

        /// <summary>قطعة من ملف: من موضع بطول محدد.</summary>
        sealed class SubStream : Stream
        {
            readonly Stream _base;
            readonly long _start;
            readonly long _length;
            long _pos;

            public SubStream(Stream baseStream, long start, long length)
            {
                _base = baseStream;
                _start = start;
                _length = length;
            }

            public override bool CanRead { get { return true; } }
            public override bool CanSeek { get { return true; } }
            public override bool CanWrite { get { return false; } }
            public override long Length { get { return _length; } }
            public override long Position
            {
                get { return _pos; }
                set { _pos = Math.Max(0, Math.Min(_length, value)); }
            }

            public override int Read(byte[] buffer, int offset, int count)
            {
                long remaining = _length - _pos;
                if (remaining <= 0) return 0;
                if (count > remaining) count = (int)remaining;
                _base.Seek(_start + _pos, SeekOrigin.Begin);
                int n = _base.Read(buffer, offset, count);
                if (n > 0) _pos += n;
                return n;
            }

            public override long Seek(long offset, SeekOrigin origin)
            {
                long target = origin == SeekOrigin.Begin ? offset
                            : origin == SeekOrigin.Current ? _pos + offset
                            : _length + offset;
                Position = target;
                return _pos;
            }

            public override void Flush() { }
            public override void SetLength(long value) { throw new NotSupportedException(); }
            public override void Write(byte[] buffer, int offset, int count) { throw new NotSupportedException(); }
        }
    }
}
