using System;
using System.Drawing;
using System.IO;
using System.Runtime.InteropServices;
using System.Threading.Tasks;
using System.Windows.Forms;
using ElgonadySetup.Ui;

namespace ElgonadySetup
{
    /// <summary>شاشة التثبيت: نفس هوية كل تطبيقات الجنيدي.</summary>
    public class SetupForm : Form
    {
        const int W = 580;
        const int H = 430;

        readonly SetupConfig _cfg;
        readonly LogoCard _logo;
        readonly Label _title, _subtitle, _pathLabel, _status, _footer;
        readonly PathField _path;
        readonly RoundButton _change, _install, _portable;
        readonly SlimProgress _progress;
        readonly CloseButton _close;
        bool _busy;

        public SetupForm(SetupConfig cfg)
        {
            _cfg = cfg;
            SuspendLayout();

            Text = "تثبيت " + cfg.name;
            FormBorderStyle = FormBorderStyle.None;
            ClientSize = new Size(W, H);
            StartPosition = FormStartPosition.CenterScreen;
            MaximizeBox = false;
            MinimizeBox = false;
            ShowInTaskbar = true;
            BackColor = Theme.Bg;
            RightToLeft = RightToLeft.Yes;
            RightToLeftLayout = false;
            DoubleBuffered = true;
            KeyPreview = true;
            Font = Theme.Font(9.5f);
            AutoScaleMode = AutoScaleMode.None;

            try
            {
                var ico = cfg.ReadIcon();
                if (ico != null)
                {
                    using (var ms = new MemoryStream(ico))
                    using (var icon = new Icon(ms, new Size(256, 256)))
                    {
                        Icon = (Icon)icon.Clone();
                        _iconImage = icon.ToBitmap();
                    }
                }
            }
            catch { }

            _close = new CloseButton { Left = 16, Top = 14, Width = 26, Height = 26 };
            _close.Click += (s, e) => { if (!_busy) Close(); };
            Controls.Add(_close);

            _logo = new LogoCard { Left = (W - 72) / 2, Top = 40, Width = 72, Height = 72, Icon = _iconImage };
            Controls.Add(_logo);

            _title = new Label
            {
                Text = cfg.name,
                Font = Theme.Font(20f, FontStyle.Bold),
                ForeColor = Theme.Ink,
                BackColor = Theme.Bg,
                AutoSize = false,
                Left = 40,
                Top = 128,
                Width = W - 80,
                Height = 36,
                TextAlign = ContentAlignment.MiddleCenter
            };
            Controls.Add(_title);

            _subtitle = new Label
            {
                Text = string.IsNullOrWhiteSpace(cfg.tagline)
                    ? "ثبّت " + cfg.name + " عشان يبقى في قائمة ابدأ وعلى سطح المكتب، ويظهر في «إضافة وإزالة البرامج»."
                    : cfg.tagline,
                ForeColor = Theme.Muted,
                BackColor = Theme.Bg,
                AutoSize = false,
                Left = 40,
                Top = 176,
                Width = W - 80,
                Height = 40,
                TextAlign = ContentAlignment.MiddleCenter
            };
            Controls.Add(_subtitle);

            _pathLabel = new Label
            {
                Text = "مكان التثبيت",
                ForeColor = Theme.Muted,
                BackColor = Theme.Bg,
                AutoSize = false,
                Left = 32,
                Top = 240,
                Width = W - 64,
                Height = 20,
                TextAlign = ContentAlignment.MiddleRight
            };
            Controls.Add(_pathLabel);

            _path = new PathField { Left = 120, Top = 268, Width = W - 120 - 32, Height = 34 };
            Controls.Add(_path);

            _change = new RoundButton { Left = 32, Top = 268, Width = 84, Height = 34, Text = "تغيير", FontSize = 9.5f, Radius = 9 };
            _change.MakeSecondary();
            _change.Click += (s, e) => Browse();
            Controls.Add(_change);

            _progress = new SlimProgress { Left = 32, Top = 306, Width = W - 64, Height = 8, Visible = false };
            Controls.Add(_progress);

            _install = new RoundButton { Left = 298, Top = 326, Width = 240, Height = 44, Text = "تثبيت", FontSize = 11.5f };
            _install.MakePrimary();
            _install.Click += async (s, e) => await DoInstall();
            Controls.Add(_install);

            _portable = new RoundButton { Left = 42, Top = 326, Width = 240, Height = 44, Text = "تشغيل من غير تثبيت", FontSize = 10.5f };
            _portable.MakeSecondary();
            _portable.Click += async (s, e) => await DoPortable();
            Controls.Add(_portable);

            _status = new Label
            {
                Text = "",
                ForeColor = Theme.Muted,
                BackColor = Theme.Bg,
                AutoSize = false,
                Left = 32,
                Top = 382,
                Width = W - 64,
                Height = 20,
                TextAlign = ContentAlignment.MiddleCenter
            };
            Controls.Add(_status);

            _footer = new Label
            {
                // علامات LTR حوالين رقم النسخة: النص عربي RTL، والنسخة لاتينية، فبتتقلب من غيرها
                Text = "النسخة \u202A" + cfg.version + "\u202C — تثبت للمستخدم الحالي، من غير صلاحيات أدمن",
                ForeColor = Theme.Muted,
                BackColor = Theme.Bg,
                AutoSize = false,
                Left = 32,
                Top = 410,
                Width = W - 64,
                Height = 18,
                TextAlign = ContentAlignment.MiddleCenter,
                Font = Theme.Font(8.5f)
            };
            Controls.Add(_footer);

            var installed = Installer.InstalledPath(cfg);
            if (installed != null)
            {
                _path.SetPath(installed);
                _install.Text = "تحديث";
            }
            else
            {
                _path.SetPath(Installer.DefaultDir(cfg));
            }

            // نسخة قديمة بمثبت تاني: نقولها للمستخدم من الأول
            try
            {
                if (Installer.InstalledPath(cfg) == null && Legacy.Find(cfg).Count > 0)
                {
                    _install.Text = "تحديث";
                    SetStatus("فيه نسخة قديمة متثبتة — هتتشال وتتحل محلها.", false, true);
                }
            }
            catch { }

            DragMoveInit(this);
            DragMoveInit(_logo);
            DragMoveInit(_title);
            DragMoveInit(_subtitle);
            DragMoveInit(_footer);
            DragMoveInit(_status);

            ResumeLayout(false);
        }

        Image _iconImage;

        void Browse()
        {
            using (var dlg = new FolderBrowserDialog())
            {
                dlg.Description = "اختار مكان التثبيت";
                dlg.UseDescriptionForTitle = true;
                if (Directory.Exists(_path.Box.Text)) dlg.SelectedPath = _path.Box.Text;
                if (dlg.ShowDialog(this) == DialogResult.OK && !string.IsNullOrWhiteSpace(dlg.SelectedPath))
                    _path.SetPath(dlg.SelectedPath);
            }
        }

        void SetBusy(bool busy)
        {
            _busy = busy;
            _install.Enabled = !busy;
            _portable.Enabled = !busy;
            _change.Enabled = !busy;
            _path.Box.Enabled = !busy;
            _progress.Visible = busy;
            _progress.Value = 0;
        }

        void SetStatus(string text, bool error = false, bool warn = false)
        {
            _status.ForeColor = error ? Theme.Error : (warn ? Theme.Warn : Theme.Muted);
            _status.Text = text;
        }

        async Task DoInstall()
        {
            var dir = (_path.Box.Text ?? "").Trim();
            if (dir.Length == 0)
            {
                SetStatus("اكتب مكان التثبيت الأول.", true);
                return;
            }

            SetBusy(true);
            SetStatus("جاري التثبيت...");

            var progress = new Progress<int>(p => _progress.Value = p / 100f);
            var error = await Task.Run(() => Installer.Install(_cfg, dir, p =>
            {
                ((IProgress<int>)progress).Report(p);
            }, m => BeginInvoke((Action)(() => SetStatus(m, false, true)))));

            if (error != null)
            {
                SetBusy(false);
                SetStatus("التثبيت فشل: " + error, true);
                return;
            }

            _progress.Value = 1;
            SetStatus("تم التثبيت. بفتح " + _cfg.name + "...");

            if (_cfg.launchAfterInstall) Installer.Launch(dir, _cfg.entryPoint);

            if (_cfg.offerDefaultApps)
            {
                ShowDoneState();
                return;
            }

            await Task.Delay(700);
            Close();
        }

        /// <summary>بعد التثبيت: خيار المتصفح الافتراضي جوّه الشاشة نفسها.</summary>
        void ShowDoneState()
        {
            _busy = false;
            _progress.Value = 1;
            SetStatus("تم التثبيت.");

            _install.Text = "خليه المتصفح الافتراضي";
            _install.Enabled = true;
            _install.Click += (s, e) =>
            {
                Installer.OpenDefaultAppsSettings();
                Close();
            };

            _portable.Text = "تمام";
            _portable.Enabled = true;
            _portable.Click += (s, e) => Close();
        }

        async Task DoPortable()
        {
            SetBusy(true);
            SetStatus("جاري التحضير...");

            var progress = new Progress<int>(p => _progress.Value = p / 100f);
            string dir = null;
            string error = null;

            await Task.Run(() =>
            {
                try
                {
                    var root = Path.Combine(Path.GetTempPath(), "Elgonady", _cfg.installDirName + "-" + _cfg.version);
                    if (Directory.Exists(root)) Installer.TryDeleteDir(root);
                    Directory.CreateDirectory(root);
                    Payload.ExtractTo(_cfg, root, p => ((IProgress<int>)progress).Report(p));
                    dir = root;
                }
                catch (Exception ex) { error = ex.Message; }
            });

            if (error != null)
            {
                SetBusy(false);
                SetStatus("مقدرتش أشغّله: " + error, true);
                return;
            }

            Installer.Launch(dir, _cfg.entryPoint);
            Close();
        }

        /* ----------------------------- شكل النافذة ----------------------------- */

        protected override void OnPaint(PaintEventArgs e)
        {
            base.OnPaint(e);
            using (var p = new Pen(Theme.Line))
                e.Graphics.DrawRectangle(p, 0, 0, Width - 1, Height - 1);
        }

        protected override void OnHandleCreated(EventArgs e)
        {
            base.OnHandleCreated(e);
            try
            {
                int pref = 2; // DWMWCP_ROUND
                DwmSetWindowAttribute(Handle, 33, ref pref, sizeof(int));
            }
            catch { }
        }

        [DllImport("dwmapi.dll")]
        static extern int DwmSetWindowAttribute(IntPtr hwnd, int attr, ref int value, int size);

        [DllImport("user32.dll")]
        static extern bool ReleaseCapture();

        [DllImport("user32.dll")]
        static extern IntPtr SendMessage(IntPtr hWnd, int msg, int wParam, int lParam);

        const int WM_NCLBUTTONDOWN = 0xA1;
        const int HTCAPTION = 0x2;

        void DragMoveInit(Control c)
        {
            c.MouseDown += (s, e) =>
            {
                if (e.Button != MouseButtons.Left) return;
                ReleaseCapture();
                SendMessage(Handle, WM_NCLBUTTONDOWN, HTCAPTION, 0);
            };
        }

        protected override bool ProcessCmdKey(ref Message msg, Keys keyData)
        {
            if (keyData == Keys.Escape && !_busy) { Close(); return true; }
            return base.ProcessCmdKey(ref msg, keyData);
        }
    }
}
