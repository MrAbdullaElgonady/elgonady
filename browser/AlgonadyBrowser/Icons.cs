using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.IO;

namespace AlgonadyBrowser
{
    /// <summary>أيقونات المتصفح — صور PNG مضمّنة في الملف التنفيذي.</summary>
    public static class Icons
    {
        static readonly Dictionary<string, Image> Cache = new Dictionary<string, Image>();

        public static Image Get(string name, int size)
        {
            var key = name + "@" + size;
            lock (Cache)
            {
                if (Cache.TryGetValue(key, out var cached)) return cached;
                try
                {
                    using (var stream = typeof(Icons).Assembly.GetManifestResourceStream("AlgonadyBrowser.icons." + name + ".png"))
                    {
                        if (stream == null) return null;
                        using (var source = Image.FromStream(stream))
                        {
                            var bmp = new Bitmap(size, size);
                            using (var g = Graphics.FromImage(bmp))
                            {
                                g.InterpolationMode = InterpolationMode.HighQualityBicubic;
                                g.SmoothingMode = SmoothingMode.AntiAlias;
                                g.PixelOffsetMode = PixelOffsetMode.HighQuality;
                                g.DrawImage(source, new Rectangle(0, 0, size, size));
                            }
                            Cache[key] = bmp;
                            return bmp;
                        }
                    }
                }
                catch { return null; }
            }
        }

        /// <summary>نفس الأيقونة بلون واحد وشفافية — للأيقونات على الخلفيات الغامقة.</summary>
        public static Image GetTinted(string name, int size, Color color, float opacity = 1f)
        {
            var key = name + "@" + size + "#" + color.ToArgb() + "@" + opacity.ToString("0.00");
            lock (Cache)
            {
                if (Cache.TryGetValue(key, out var cached)) return cached;
                var source = Get(name, size);
                if (source == null) return null;
                try
                {
                    var bmp = new Bitmap(size, size);
                    using (var g = Graphics.FromImage(bmp))
                    using (var attrs = new System.Drawing.Imaging.ImageAttributes())
                    {
                        var cm = new System.Drawing.Imaging.ColorMatrix(new float[][]
                        {
                            new float[] { 0, 0, 0, 0, 0 },
                            new float[] { 0, 0, 0, 0, 0 },
                            new float[] { 0, 0, 0, 0, 0 },
                            new float[] { 0, 0, 0, opacity, 0 },
                            new float[] { color.R / 255f, color.G / 255f, color.B / 255f, 0, 1 }
                        });
                        attrs.SetColorMatrix(cm);
                        g.DrawImage(source, new Rectangle(0, 0, size, size), 0, 0, source.Width, source.Height,
                            GraphicsUnit.Pixel, attrs);
                    }
                    Cache[key] = bmp;
                    return bmp;
                }
                catch { return null; }
            }
        }
    }
}
