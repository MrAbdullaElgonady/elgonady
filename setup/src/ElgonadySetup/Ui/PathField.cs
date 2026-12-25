using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Runtime.InteropServices;
using System.Windows.Forms;

namespace ElgonadySetup.Ui
{
    /// <summary>خانة المسار: خلفية بيضا بحواف مدوّرة وجواها مربع نص.</summary>
    public class PathField : Control
    {
        public readonly TextBox Box;
        public int Radius = 9;

        public PathField()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint |
                     ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw, true);
            BackColor = Theme.Bg;
            Box = new TextBox
            {
                BorderStyle = BorderStyle.None,
                BackColor = Color.White,
                ForeColor = Theme.Ink,
                RightToLeft = RightToLeft.No,
                TextAlign = HorizontalAlignment.Left,
                Font = Theme.Font(9.5f)
            };
            Controls.Add(Box);
        }

        [DllImport("user32.dll", CharSet = CharSet.Auto)]
        static extern IntPtr SendMessage(IntPtr hWnd, int msg, IntPtr wParam, IntPtr lParam);
        const int EM_SETSEL = 0xB1;
        const int EM_SCROLLCARET = 0xB7;

        /// <summary>بتحط المسار وتخلّي الخانة تعرض آخره (اسم المجلد) مش أوله.</summary>
        public void SetPath(string path)
        {
            Box.Text = path ?? "";
            Box.SelectionStart = Box.Text.Length;
            Box.SelectionLength = 0;
            if (Box.IsHandleCreated)
            {
                SendMessage(Box.Handle, EM_SETSEL, (IntPtr)Box.Text.Length, (IntPtr)Box.Text.Length);
                SendMessage(Box.Handle, EM_SCROLLCARET, IntPtr.Zero, IntPtr.Zero);
            }
        }

        protected override void OnResize(EventArgs e)
        {
            base.OnResize(e);
            int h = Box.PreferredHeight;
            Box.SetBounds(13, Math.Max(0, (Height - h) / 2), Math.Max(10, Width - 26), h);
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            var g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            var r = new Rectangle(0, 0, Width - 1, Height - 1);
            using (var path = Draw.Round(r, Radius))
            {
                using (var b = new SolidBrush(Color.White)) g.FillPath(b, path);
                using (var p = new Pen(Theme.Line)) g.DrawPath(p, path);
            }
        }
    }
}
