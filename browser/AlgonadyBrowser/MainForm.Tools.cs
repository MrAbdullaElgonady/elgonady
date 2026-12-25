using System;
using System.Collections.Generic;
using System.Drawing;
using System.Linq;
using System.Text.Json;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;

namespace AlgonadyBrowser
{
    public partial class MainForm
    {
        /* --------------------------------- القائمة -------------------------------- */

        void ShowMainMenu()
        {
            var menu = new ContextMenuStrip { RightToLeft = RightToLeft.Yes, Font = new Font("Segoe UI", 9.5f) };

            void Add(string text, Action action, string shortcut = null)
            {
                var item = new ToolStripMenuItem(text);
                if (shortcut != null) item.ShortcutKeyDisplayString = shortcut;
                item.Click += (s, e) => { try { action(); } catch { } };
                menu.Items.Add(item);
            }

            Add("تبويب جديد", () => CreateTab(InternalPages.Host + "newtab"), "Ctrl+T");
            Add("إعادة فتح تبويب مقفول", ReopenClosedTab, "Ctrl+Shift+T");
            Add("نافذة تصفح خفي", () => new MainForm(null, true).Show(), "Ctrl+Shift+N");
            menu.Items.Add(new ToolStripSeparator());
            Add("الإشارات المرجعية", () => NavigateActive(InternalPages.Host + "bookmarks"));
            Add("التاريخ", () => NavigateActive(InternalPages.Host + "history"));
            Add("التحميلات", () => NavigateActive(InternalPages.Host + "downloads"));
            menu.Items.Add(new ToolStripSeparator());
            Add("أضف الصفحة إلى الإشارات", ToggleBookmark, "Ctrl+D");
            Add("انسخ رابط الصفحة", CopyLink);
            Add("بحث في الصفحة", FindInPage, "Ctrl+F");
            Add("تكبير الصفحة", () => ZoomBy(0.1m), "Ctrl+=");
            Add("تصغير الصفحة", () => ZoomBy(-0.1m), "Ctrl+-");
            Add("الحجم الطبيعي", () => SetZoom(1.0), "Ctrl+0");
            Add("طباعة الصفحة", PrintPage, "Ctrl+P");
            Add("وضع القراءة", ToggleReadMode, "Ctrl+Shift+R");
            Add("حفظ الصفحة", SavePage, "Ctrl+S");
            Add("مشاركة الرابط", SharePage);
            Add("بحث صوتي", VoiceSearch);
            menu.Items.Add(new ToolStripSeparator());
            Add("فتح في المتصفح الافتراضي", OpenInDefaultBrowser);
            Add("استعادة التابات السابقة", RestoreSession);
            Add("مسح صلاحيات المواقع", ClearSitePermissions);
            Add("الإعدادات", () => NavigateActive(InternalPages.Host + "settings"));
            Add("التشخيص", () => NavigateActive(InternalPages.Host + "diag"));

            menu.Show(btnMenu, new Point(0, btnMenu.Height));
        }

        void CopyLink()
        {
            if (active == null || string.IsNullOrEmpty(active.Url)) return;
            try { Clipboard.SetText(active.Url); } catch { }
        }

        void OpenInDefaultBrowser()
        {
            if (active == null || string.IsNullOrEmpty(active.Url)) return;
            try { System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo(active.Url) { UseShellExecute = true }); } catch { }
        }

        void PrintPage()
        {
            try { active?.View?.CoreWebView2?.ShowPrintUI(CoreWebView2PrintDialogKind.Browser); } catch { }
        }

        void FindInPage()
        {
            var text = PromptDialog.Ask(this, "بحث في الصفحة", new[] { "الكلمة" }, new string[0]);
            if (text == null || string.IsNullOrWhiteSpace(text[0])) return;
            var js = "window.find(" + JsonSerializer.Serialize(text[0]) + ", false, false, true);";
            try { _ = active?.View?.CoreWebView2?.ExecuteScriptAsync(js); } catch { }
        }

        void ZoomBy(decimal delta)
        {
            try
            {
                var z = active?.View?.ZoomFactor ?? 1.0;
                SetZoom(Math.Max(0.3, Math.Min(3.0, z + (double)delta)));
            }
            catch { }
        }

        void SetZoom(double value)
        {
            try { if (active?.View != null) active.View.ZoomFactor = value; } catch { }
        }

        /* -------------------------------- الإشارات -------------------------------- */

        void ToggleBookmark()
        {
            if (active == null || string.IsNullOrEmpty(active.Url)) return;
            if (active.Url.StartsWith(InternalPages.Host)) return;

            var existing = Store.Data.Bookmarks.FirstOrDefault(b => b.Url == active.Url);
            if (existing != null)
            {
                Store.Data.Bookmarks.Remove(existing);
                Store.Save();
                SyncStarButton();
                SendBookmarksToAll();
                return;
            }

            var values = PromptDialog.Ask(this, "إضافة إلى الإشارات",
                new[] { "الاسم", "المجلد (اختياري)" },
                new[] { active.Title ?? active.Url, "" });
            if (values == null) return;

            Store.Data.Bookmarks.Insert(0, new Bookmark
            {
                Id = Store.NewId("b"),
                Url = active.Url,
                Title = string.IsNullOrWhiteSpace(values[0]) ? active.Url : values[0],
                Folder = values.Length > 1 ? values[1] : "",
                Added = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds()
            });
            Store.Save();
            SyncStarButton();
            SendBookmarksToAll();
        }

        void SendBookmarksToAll()
        {
            PostToPage("bookmarks", new
            {
                type = "bookmarks",
                items = Store.Data.Bookmarks.Select(b => new { id = b.Id, url = b.Url, title = b.Title, folder = b.Folder })
            });
        }

        void AddShortcutPrompt(BrowserTab tab)
        {
            var values = PromptDialog.Ask(this, "اختصار جديد",
                new[] { "الاسم", "العنوان" },
                new[] { active?.Title ?? "", active?.Url ?? "" });
            if (values == null) return;
            var url = NormalizeInput(values[1] ?? "");
            if (string.IsNullOrWhiteSpace(values[1])) return;

            Store.Data.Shortcuts.Add(new ShortcutItem
            {
                Id = Store.NewId("s"),
                Title = string.IsNullOrWhiteSpace(values[0]) ? url : values[0],
                Url = url
            });
            Store.Save();
            SendShortcuts(tab ?? active);
        }

        /* -------------------------------- الإعدادات ------------------------------- */

        void ApplySetting(string key, JsonElement root)
        {
            var s = Store.Data.Settings;
            switch (key)
            {
                case "searchEngine":
                    s.SearchEngine = JStr(root, "value");
                    break;
                case "adblock":
                    s.Adblock = JBool(root, "value");
                    break;
                case "darkMode":
                    s.DarkMode = JBool(root, "value");
                    foreach (var t in tabs)
                    {
                        try
                        {
                            if (t.View?.CoreWebView2?.Profile != null)
                            {
                                t.View.CoreWebView2.Profile.PreferredColorScheme = s.DarkMode
                                    ? CoreWebView2PreferredColorScheme.Dark
                                    : CoreWebView2PreferredColorScheme.Light;
                            }
                        }
                        catch { }
                    }
                    break;
                case "gpu":
                    s.GpuEnabled = JBool(root, "value");
                    MessageBox.Show("تغيير تسريع الرسومات هيتطبق لما تقفل المتصفح وتفتحه تاني.",
                        "إعادة تشغيل مطلوبة", MessageBoxButtons.OK, MessageBoxIcon.Information);
                    break;
                case "fontSize":
                    s.FontSize = JInt(root, "value", 100);
                    SetZoom(s.FontSize / 100.0);
                    break;
                case "homePage":
                    s.HomePage = JStr(root, "value");
                    break;
            }
            Store.Save();
        }

        /* ------------------------------ اختصارات لوحة ----------------------------- */

        protected override bool ProcessCmdKey(ref Message msg, Keys keyData)
        {
            if ((keyData & Keys.Control) == Keys.Control)
            {
                var key = keyData & Keys.KeyCode;
                var shift = (keyData & Keys.Shift) == Keys.Shift;
                if (key == Keys.T && shift) { ReopenClosedTab(); return true; }
                if (key == Keys.T) { CreateTab(InternalPages.Host + "newtab"); return true; }
                if (key == Keys.W) { CloseTab(active); return true; }
                if (key == Keys.L) { txtAddress.Focus(); txtAddress.SelectAll(); return true; }
                if (key == Keys.R && shift) { ToggleReadMode(); return true; }
                if (key == Keys.R) { ReloadOrStop(); return true; }
                if (key == Keys.D) { ToggleBookmark(); return true; }
                if (key == Keys.H) { NavigateActive(InternalPages.Host + "history"); return true; }
                if (key == Keys.J) { NavigateActive(InternalPages.Host + "downloads"); return true; }
                if (key == Keys.F) { FindInPage(); return true; }
                if (key == Keys.P) { PrintPage(); return true; }
                if (key == Keys.S) { SavePage(); return true; }
                if (key == Keys.Tab) { CycleTab(); return true; }
                if (key == Keys.Oemplus || key == Keys.Add) { ZoomBy(0.1m); return true; }
                if (key == Keys.OemMinus || key == Keys.Subtract) { ZoomBy(-0.1m); return true; }
                if (key == Keys.D0 || key == Keys.NumPad0) { SetZoom(1.0); return true; }
            }
            if (keyData == Keys.F5) { ReloadOrStop(); return true; }
            if (keyData == Keys.BrowserBack || ((keyData & Keys.Alt) == Keys.Alt && (keyData & Keys.KeyCode) == Keys.Left))
            {
                NavGoBack();
                return true;
            }
            if (keyData == Keys.BrowserForward || ((keyData & Keys.Alt) == Keys.Alt && (keyData & Keys.KeyCode) == Keys.Right))
            {
                NavGoForward();
                return true;
            }
            return base.ProcessCmdKey(ref msg, keyData);
        }

        void CycleTab()
        {
            if (tabs.Count < 2) return;
            var idx = tabs.IndexOf(active);
            ActivateTab(tabs[(idx + 1) % tabs.Count]);
        }
    }

    /// <summary>نافذة إدخال بسيطة بالعربي.</summary>
    public static class PromptDialog
    {
        public static string[] Ask(IWin32Window owner, string title, string[] labels, string[] values)
        {
            using (var form = new Form())
            {
                form.Text = title;
                form.Width = 420;
                form.Height = 150 + labels.Length * 52;
                form.StartPosition = FormStartPosition.CenterParent;
                form.RightToLeft = RightToLeft.Yes;
                form.RightToLeftLayout = true;
                form.FormBorderStyle = FormBorderStyle.FixedDialog;
                form.MaximizeBox = false;
                form.MinimizeBox = false;
                form.Font = new Font("Segoe UI", 9.5f);

                var boxes = new List<TextBox>();
                int top = 16;
                for (int i = 0; i < labels.Length; i++)
                {
                    var lbl = new Label { Text = labels[i], Left = 16, Top = top, Width = 370, TextAlign = ContentAlignment.MiddleRight };
                    var box = new TextBox
                    {
                        Left = 16,
                        Top = top + 22,
                        Width = 370,
                        RightToLeft = RightToLeft.No,
                        Text = (values != null && i < values.Length && values[i] != null) ? values[i] : ""
                    };
                    boxes.Add(box);
                    form.Controls.Add(lbl);
                    form.Controls.Add(box);
                    top += 52;
                }

                var ok = new Button { Text = "حفظ", Left = 16, Top = top + 8, Width = 100, DialogResult = DialogResult.OK };
                var cancel = new Button { Text = "إلغاء", Left = 126, Top = top + 8, Width = 100, DialogResult = DialogResult.Cancel };
                form.Controls.Add(ok);
                form.Controls.Add(cancel);
                form.AcceptButton = ok;
                form.CancelButton = cancel;

                if (boxes.Count > 0) form.ActiveControl = boxes[0];

                if (form.ShowDialog(owner) != DialogResult.OK) return null;
                return boxes.Select(b => b.Text).ToArray();
            }
        }
    }
}
