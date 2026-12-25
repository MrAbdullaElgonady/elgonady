using System;
using System.Drawing;
using System.Windows.Forms;
using ElgonadySetup.Ui;

namespace ElgonadySetup
{
    /// <summary>شاشة خطأ بسيطة، من غير MessageBox.</summary>
    public class FatalForm : Form
    {
        public FatalForm(string message)
        {
            Text = "خطأ";
            FormBorderStyle = FormBorderStyle.None;
            ClientSize = new Size(480, 200);
            StartPosition = FormStartPosition.CenterScreen;
            BackColor = Theme.Bg;
            RightToLeft = RightToLeft.Yes;
            DoubleBuffered = true;
            Font = Theme.Font(10f);

            var label = new Label
            {
                Text = message,
                ForeColor = Theme.Ink,
                BackColor = Theme.Bg,
                AutoSize = false,
                Left = 24,
                Top = 40,
                Width = 432,
                Height = 80,
                TextAlign = ContentAlignment.MiddleCenter
            };
            Controls.Add(label);

            var ok = new RoundButton { Left = 140, Top = 132, Width = 200, Height = 42, Text = "تمام" };
            ok.MakePrimary();
            ok.Click += (s, e) => Close();
            Controls.Add(ok);
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            base.OnPaint(e);
            using (var p = new Pen(Theme.Line)) e.Graphics.DrawRectangle(p, 0, 0, Width - 1, Height - 1);
        }
    }
}
