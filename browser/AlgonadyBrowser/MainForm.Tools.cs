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

        ContextMenuStrip mainMenu, overflowMenu, pageMenu;
        CoreWebView2Deferral pageMenuDeferral;

        void OnPageMenuClosed(object sender, ToolStripDropDownClosedEventArgs e)
        {
            try
            {
                if (pageMenuDeferral != null)
                {
                    pageMenuDeferral.Complete();
                    pageMenuDeferral = null;
                }
            }
            catch (Exception ex) { Log.Exception("page-menu-deferral", ex); }
        }

        void ShowMainMenu()
        {
            if (mainMenu != null && mainMenu.Visible)
            {
                try { mainMenu.Close(); } catch { }
                return;
            }
            if ((DateTime.Now - BrandMenu.LastClosed).TotalMilliseconds < 250) return;

            Log.Step("menu:main");
            var menu = BrandMenu.Reset(ref mainMenu);
            var b = BrandMenuRenderer.Cream;
            menu.Items.Add(BrandMenu.Item("تبويب جديد", "plus", () => CreateTab(InternalPages.Host + "newtab"), "Ctrl+T"));
            menu.Items.Add(BrandMenu.Item("إعادة فتح تبويب مقفول", "reload", ReopenClosedTab, "Ctrl+Shift+T"));
            menu.Items.Add(BrandMenu.Item("نافذة تصفح خفي", "shield", () => new MainForm(null, true).Show(), "Ctrl+Shift+N"));
            BrandMenu.Sep(menu);
            menu.Items.Add(BrandMenu.Item("الإشارات المرجعية", "bookmark", () => NavigateActive(InternalPages.Host + "bookmarks")));
            menu.Items.Add(BrandMenu.Item("التاريخ", "clock", () => NavigateActive(InternalPages.Host + "history")));
            menu.Items.Add(BrandMenu.Item("التحميلات", "download", () => NavigateActive(InternalPages.Host + "downloads")));
            var adItem = BrandMenu.Item(
                Store.Data.Settings.Adblock ? "مانع الإعلانات: مفعّل" : "مانع الإعلانات: متوقف",
                "shield", ToggleAdblock);
            try { adItem.Checked = Store.Data.Settings.Adblock; } catch { }
            menu.Items.Add(adItem);
            BrandMenu.Sep(menu);
            menu.Items.Add(BrandMenu.Item("أضف الصفحة إلى الإشارات", "star", ToggleBookmark, "Ctrl+D"));
            menu.Items.Add(BrandMenu.Item("انسخ رابط الصفحة", "external", CopyLink));
            menu.Items.Add(BrandMenu.Item("بحث في الصفحة", "search", FindInPage, "Ctrl+F"));
            menu.Items.Add(BrandMenu.Item("تكبير الصفحة", "plus", () => ZoomBy(0.1m), "Ctrl+="));
            menu.Items.Add(BrandMenu.Item("تصغير الصفحة", "minus", () => ZoomBy(-0.1m), "Ctrl+-"));
            menu.Items.Add(BrandMenu.Item("الحجم الطبيعي", "reload", () => SetZoom(1.0), "Ctrl+0"));
            menu.Items.Add(BrandMenu.Item("طباعة الصفحة", "printer", PrintPage, "Ctrl+P"));
            menu.Items.Add(BrandMenu.Item("وضع القراءة", "reading", ToggleReadMode, "Ctrl+Shift+R"));
            menu.Items.Add(BrandMenu.Item("حفظ الصفحة", "save", SavePage, "Ctrl+S"));
            menu.Items.Add(BrandMenu.Item("مشاركة الرابط", "share", SharePage));
            menu.Items.Add(BrandMenu.Item("بحث صوتي", "mic", VoiceSearch));
            BrandMenu.Sep(menu);
            menu.Items.Add(BrandMenu.Item("فتح في المتصفح الافتراضي", "globe", OpenInDefaultBrowser));
            menu.Items.Add(BrandMenu.Item("استعادة التابات السابقة", "clock", RestoreSession));
            menu.Items.Add(BrandMenu.Item("مسح صلاحيات المواقع", "shield", ClearSitePermissions));
            menu.Items.Add(BrandMenu.Item("الإعدادات", "gear", () => NavigateActive(InternalPages.Host + "settings")));
            menu.Items.Add(BrandMenu.Item("التشخيص", "activity", () => NavigateActive(InternalPages.Host + "diag")));
            if (Installer.IsInstalled && Installer.RunningFromInstall)
            {
                BrandMenu.Sep(menu);
                menu.Items.Add(BrandMenu.Item("إلغاء تثبيت المتصفح", "power", UninstallApp, null, true));
            }

            BrandMenu.Show(menu, btnMenu);
        }

        void ToggleAdblock()
        {
            Store.Data.Settings.Adblock = !Store.Data.Settings.Adblock;
            Store.Save();
            Log.Write("adblock", Store.Data.Settings.Adblock ? "on" : "off");
            ShowStatus(Store.Data.Settings.Adblock ? "مانع الإعلانات اتفعّل" : "مانع الإعلانات اتوقف");
            if (active != null && !string.IsNullOrEmpty(active.Url)) ReloadOrStopReload();
        }

        void ReloadOrStopReload()
        {
            try { active?.View?.CoreWebView2?.Reload(); } catch { }
        }

        void ShowTabsOverflowMenu()
        {
            if (overflowMenu != null && overflowMenu.Visible)
            {
                try { overflowMenu.Close(); } catch { }
                return;
            }
            if ((DateTime.Now - BrandMenu.LastClosed).TotalMilliseconds < 250) return;

            var menu = BrandMenu.Reset(ref overflowMenu);
            var hidden = tabs.Where(t => t.Header != null && !t.Header.Visible).ToList();
            foreach (var t in hidden)
            {
                var tab = t;
                var title = string.IsNullOrWhiteSpace(tab.Title) ? "تبويب" : tab.Title;
                menu.Items.Add(BrandMenu.Item(title, "globe", () => ActivateTab(tab)));
            }
            BrandMenu.Show(menu, btnOverflow);
        }

        void UninstallApp()
        {
            var answer = MessageBox.Show(
                "هيتم إزالة «متصفح الجنيدي» من الجهاز: الملفات والاختصارات.\n\n" +
                "تحب تمسح كمان بياناتك (الإشارات والتاريخ والإعدادات)؟",
                "إلغاء التثبيت", MessageBoxButtons.YesNoCancel, MessageBoxIcon.Question);

            if (answer == DialogResult.Cancel) return;
            Installer.Uninstall(answer == DialogResult.Yes);
            Application.Exit();
        }

        void ShowPageContextMenu(CoreWebView2 core, BrowserTab tab, CoreWebView2ContextMenuRequestedEventArgs e)
        {
            var deferral = e.GetDeferral();

            // كليك يمين تاني والقايمة مفتوحة → تقفل، مش تفتح واحدة تانية
            if (pageMenu != null && pageMenu.Visible)
            {
                try { pageMenu.Close(); } catch { }
                try { deferral.Complete(); } catch { }
                e.Handled = true;
                return;
            }

            pageMenuDeferral = deferral;
            var menu = BrandMenu.Reset(ref pageMenu);
            void Add(string text, string icon, Action action) { menu.Items.Add(BrandMenu.Item(text, icon, action)); }
            void Sep() { BrandMenu.Sep(menu); }

            var link = e.ContextMenuTarget?.LinkUri;
            var selection = e.ContextMenuTarget?.SelectionText;
            var source = e.ContextMenuTarget?.SourceUri;
            var editable = e.ContextMenuTarget?.IsEditable == true;

            if (!string.IsNullOrEmpty(link))
            {
                Add("افتح اللينك في تاب جديد", "plus", () => CreateTab(link));
                Add("انسخ اللينك", "external", () => { try { Clipboard.SetText(link); } catch { } });
                Sep();
            }
            if (!string.IsNullOrEmpty(selection))
            {
                Add("انسخ المحدد", "save", () => { try { Clipboard.SetText(selection); } catch { } });
                Add("ابحث عن المحدد", "search", () => CreateTab(SearchUrl(selection)));
                Sep();
            }
            if (editable)
            {
                Add("لصق", "save", () => { try { core.ExecuteScriptAsync("document.execCommand('paste')"); } catch { } });
                Sep();
            }
            if (core.CanGoBack) Add("رجوع", "forward", () => core.GoBack());
            if (core.CanGoForward) Add("تقدّم", "back", () => core.GoForward());
            Add("إعادة تحميل", "reload", () => core.Reload());
            Sep();
            Add("حفظ الصفحة", "save", SavePage);
            Add("وضع القراءة", "reading", ToggleReadMode);
            Add("طباعة", "printer", PrintPage);
            Sep();
            Add("تحديد الكل", "menu", () => { try { core.ExecuteScriptAsync("document.execCommand('selectAll')"); } catch { } });
            if (!string.IsNullOrEmpty(source)) Add("انسخ عنوان الصفحة", "globe", () => { try { Clipboard.SetText(core.Source); } catch { } });

            menu.Closed -= OnPageMenuClosed;
            menu.Closed += OnPageMenuClosed;
            e.Handled = true;
            var screenPoint = tab.View.PointToScreen(e.Location);
            BrandMenu.ShowAt(menu, screenPoint, tab.View);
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
                if (key == Keys.L) { BeginAddressEdit(); return true; }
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
            if (keyData == Keys.F11)
            {
                SetFullScreen(!isFullScreen);
                return true;
            }
            if (keyData == Keys.Escape && isFullScreen)
            {
                SetFullScreen(false);
                return true;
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
