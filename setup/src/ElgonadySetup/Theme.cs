using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Text;
using System.Reflection;
using System.Runtime.InteropServices;

namespace ElgonadySetup
{
    /// <summary>ألوان وخطوط الهوية المشتركة لكل مثبتات الجنيدي.</summary>
    public static class Theme
    {
        public static readonly Color Bg = Color.FromArgb(250, 247, 240);
        public static readonly Color Card = Color.White;
        public static readonly Color Primary = Color.FromArgb(11, 122, 72);
        public static readonly Color PrimaryHover = Color.FromArgb(10, 110, 65);
        public static readonly Color PrimaryDown = Color.FromArgb(8, 92, 54);
        public static readonly Color Secondary = Color.FromArgb(243, 238, 226);
        public static readonly Color SecondaryHover = Color.FromArgb(236, 229, 213);
        public static readonly Color Ink = Color.FromArgb(11, 61, 46);
        public static readonly Color Muted = Color.FromArgb(108, 122, 115);
        public static readonly Color Line = Color.FromArgb(228, 222, 208);
        public static readonly Color Error = Color.FromArgb(176, 58, 46);
        public static readonly Color Warn = Color.FromArgb(150, 96, 20);

        static readonly PrivateFontCollection Fonts = new PrivateFontCollection();
        static readonly List<GCHandle> Pins = new List<GCHandle>();
        static string _family;

        public static void Init()
        {
            foreach (var name in new[] { "Tajawal-Regular.ttf", "Tajawal-Bold.ttf", "Tajawal-Medium.ttf", "Tajawal-ExtraBold.ttf" })
            {
                try
                {
                    using (var s = Assembly.GetExecutingAssembly().GetManifestResourceStream(name))
                    {
                        if (s == null) continue;
                        var buf = new byte[s.Length];
                        s.Read(buf, 0, buf.Length);
                        var h = GCHandle.Alloc(buf, GCHandleType.Pinned);
                        Pins.Add(h);
                        Fonts.AddMemoryFont(h.AddrOfPinnedObject(), buf.Length);
                    }
                }
                catch { }
            }
            _family = Fonts.Families.Length > 0 ? Fonts.Families[0].Name : "Segoe UI";
        }

        public static string Family { get { return _family ?? "Segoe UI"; } }

        public static Font Font(float size, FontStyle style = FontStyle.Regular)
        {
            try { return new Font(Family, size, style, GraphicsUnit.Point); }
            catch { try { return new Font("Segoe UI", size, style, GraphicsUnit.Point); } catch { return SystemFonts.DefaultFont; } }
        }
    }
}
