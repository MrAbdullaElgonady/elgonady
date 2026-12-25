using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace ElgonadySetup.Ui
{
    /// <summary>شريط تقدّم رفيع بحواف مدوّرة.</summary>
    public class SlimProgress : Control
    {
        float _value;

        public SlimProgress()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint |
                     ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw, true);
            BackColor = Theme.Bg;
        }

        public float Value
        {
            get { return _value; }
            set
            {
                var v = value;
                if (v < 0) v = 0;
                if (v > 1) v = 1;
                if (Math.Abs(v - _value) > 0.001f) { _value = v; Invalidate(); }
            }
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            var g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            var r = new Rectangle(0, 0, Width - 1, Height - 1);
            using (var path = Draw.Round(r, Height / 2))
            using (var b = new SolidBrush(Color.FromArgb(232, 226, 212))) g.FillPath(b, path);

            int w = (int)Math.Round((Width - 1) * _value);
            if (w > Height)
            {
                var f = new Rectangle(0, 0, w, Height - 1);
                using (var path = Draw.Round(f, Height / 2))
                using (var b = new SolidBrush(Theme.Primary)) g.FillPath(b, path);
            }
        }
    }
}
