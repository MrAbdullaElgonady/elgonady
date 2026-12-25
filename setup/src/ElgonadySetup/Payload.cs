using System;
using System.IO;
using System.IO.Compression;

namespace ElgonadySetup
{
    /// <summary>قراءة محتوى التطبيق المضغوط المدمج في نهاية ملف المثبت.</summary>
    public static class Payload
    {
        public static void ExtractTo(SetupConfig cfg, string targetDir, Action<int> progress)
        {
            using (var file = File.OpenRead(cfg.SelfPath))
            using (var sub = new SubStream(file, cfg.PayloadOffset, cfg.PayloadLength))
            using (var zip = new ZipArchive(sub, ZipArchiveMode.Read))
            {
                int total = Math.Max(1, zip.Entries.Count);
                int done = 0;
                foreach (var entry in zip.Entries)
                {
                    var rel = entry.FullName.Replace('\\', '/').TrimStart('/');
                    if (string.IsNullOrEmpty(rel)) { done++; continue; }
                    var dest = Path.GetFullPath(Path.Combine(targetDir, rel.Replace('/', Path.DirectorySeparatorChar)));
                    if (!dest.StartsWith(Path.GetFullPath(targetDir), StringComparison.OrdinalIgnoreCase))
                        throw new IOException("مسار غير مسموح في المحتوى: " + rel);

                    if (rel.EndsWith("/"))
                    {
                        Directory.CreateDirectory(dest);
                    }
                    else
                    {
                        Directory.CreateDirectory(Path.GetDirectoryName(dest));
                        entry.ExtractToFile(dest, true);
                        try
                        {
                            if ((entry.ExternalAttributes & 0x10) != 0) { }
                        }
                        catch { }
                    }
                    done++;
                    if (progress != null && (done % 8 == 0 || done == total))
                        progress((int)Math.Round(done * 100.0 / total));
                }
                if (progress != null) progress(100);
            }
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
