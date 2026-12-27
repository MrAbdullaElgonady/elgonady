using System;
using System.Collections.Generic;
using System.Drawing;
using System.IO;
using System.Linq;
using System.Text;
using System.Text.Json;
using System.Threading.Tasks;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;

namespace AlgonadyBrowser
{
    public partial class MainForm
    {
        string readModeOriginalUrl = null;

        /* -------------------------------- وضع القراءة ----------------------------- */

        const string ReadExtractScript = """
(function(){
  try{
    var cands = document.querySelectorAll('article, main, [role="main"], .article, .post, .entry-content, .post-content, #content, .content');
    var best = null, bestLen = 0;
    for (var i=0;i<cands.length;i++){
      var t = cands[i].innerText || '';
      if (t.length > bestLen){ bestLen = t.length; best = cands[i]; }
    }
    var src = best || document.body;
    var clone = src.cloneNode(true);
    var junk = clone.querySelectorAll('script, style, nav, header, footer, aside, form, iframe, noscript, button, .ads, .ad, .share, .comments');
    for (var j=0;j<junk.length;j++){ junk[j].parentNode.removeChild(junk[j]); }
    var text = (clone.innerText || '').replace(/\s+/g,' ').trim();
    return JSON.stringify({ title: document.title || '', html: clone.innerHTML || '', text: text, url: location.href, words: text.split(' ').length });
  } catch(e){ return JSON.stringify({ error: String(e) }); }
})();
""";

        async void ToggleReadMode()
        {
            try { await ToggleReadModeCore(); }
            catch (Exception ex) { Log.Crash("ToggleReadMode", "", ex); }
        }

        async Task ToggleReadModeCore()
        {
            var core = active?.View?.CoreWebView2;
            if (core == null) return;

            if (readModeOriginalUrl != null)
            {
                var back = readModeOriginalUrl;
                readModeOriginalUrl = null;
                NavigateActive(back);
                return;
            }

            try
            {
                var raw = await core.ExecuteScriptAsync(ReadExtractScript);
                if (string.IsNullOrEmpty(raw) || raw == "null") return;

                var inner = JsonSerializer.Deserialize<string>(raw);
                using (var doc = JsonDocument.Parse(inner))
                {
                    var root = doc.RootElement;
                    if (root.TryGetProperty("error", out var err))
                    {
                        MessageBox.Show("تعذر استخراج نص الصفحة: " + err.GetString(), "وضع القراءة",
                            MessageBoxButtons.OK, MessageBoxIcon.Warning);
                        return;
                    }

                    var title = root.GetProperty("title").GetString();
                    var html = root.GetProperty("html").GetString();
                    var words = root.TryGetProperty("words", out var w) ? w.GetInt32() : 0;
                    var url = root.GetProperty("url").GetString();
                    var minutes = Math.Max(1, (int)Math.Round(words / 200.0));

                    if (string.IsNullOrWhiteSpace(html) || words < 40)
                    {
                        MessageBox.Show("الصفحة دي مفيش فيها نص كفاية لوضع القراءة.", "وضع القراءة",
                            MessageBoxButtons.OK, MessageBoxIcon.Information);
                        return;
                    }

                    readModeOriginalUrl = url;

                    var page =
                        "<!doctype html><html lang=\"ar\" dir=\"auto\"><head><meta charset=\"utf-8\">" +
                        "<style>body{margin:0;background:#fbfbfa;color:#1c2126;" +
                        "font-family:'Segoe UI',Tahoma,Arial;line-height:1.95}" +
                        ".wrap{max-width:720px;margin:0 auto;padding:40px 26px 90px}" +
                        "h1{font-size:26px;line-height:1.5;margin:0 0 10px}" +
                        ".meta{color:#7b8794;font-size:12.5px;margin-bottom:26px}" +
                        "img{max-width:100%;height:auto;border-radius:8px}" +
                        "a{color:#1a73e8}pre{background:#f0f2f5;padding:12px;border-radius:8px;overflow:auto}" +
                        "blockquote{border-inline-start:3px solid #d7dee8;margin:16px 0;padding:4px 16px;color:#4a5663}" +
                        "p{font-size:17px}</style></head><body><div class=\"wrap\">" +
                        "<h1>" + System.Security.SecurityElement.Escape(title ?? "") + "</h1>" +
                        "<div class=\"meta\">" + minutes + " دقايق قراءة — " +
                        System.Security.SecurityElement.Escape(url ?? "") + "</div>" + html +
                        "</div></body></html>";

                    core.NavigateToString(page);
                }
            }
            catch (Exception ex)
            {
                MessageBox.Show("وضع القراءة مشتغلش: " + ex.Message, "وضع القراءة",
                    MessageBoxButtons.OK, MessageBoxIcon.Warning);
            }
        }

        /* -------------------------------- حفظ الصفحة ----------------------------- */

        async void SavePage()
        {
            try { await SavePageCore(); }
            catch (Exception ex) { Log.Crash("SavePage", "", ex); }
        }

        async Task SavePageCore()
        {
            var core = active?.View?.CoreWebView2;
            if (core == null || string.IsNullOrEmpty(active.Url)) return;
            try
            {
                var result = await core.CallDevToolsProtocolMethodAsync("Page.captureSnapshot", "{}");
                using (var doc = JsonDocument.Parse(result))
                {
                    var mhtml = doc.RootElement.GetProperty("data").GetString();
                    var dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), "Downloads");
                    Directory.CreateDirectory(dir);
                    var name = SanitizeFileName(string.IsNullOrWhiteSpace(active.Title) ? "صفحة" : active.Title);
                    var path = Path.Combine(dir, name + ".mhtml");
                    int n = 1;
                    while (File.Exists(path)) path = Path.Combine(dir, name + " (" + (++n) + ").mhtml");
                    File.WriteAllText(path, mhtml, Encoding.UTF8);
                    MessageBox.Show("اتحفظت الصفحة في:\n" + path, "حفظ الصفحة",
                        MessageBoxButtons.OK, MessageBoxIcon.Information);
                }
            }
            catch (Exception ex)
            {
                MessageBox.Show("تعذر حفظ الصفحة: " + ex.Message, "حفظ الصفحة",
                    MessageBoxButtons.OK, MessageBoxIcon.Warning);
            }
        }

        static string SanitizeFileName(string name)
        {
            var bad = Path.GetInvalidFileNameChars();
            var sb = new StringBuilder();
            foreach (var c in name) sb.Append(bad.Contains(c) ? '_' : c);
            var s = sb.ToString().Trim();
            if (s.Length > 80) s = s.Substring(0, 80);
            return string.IsNullOrWhiteSpace(s) ? "صفحة" : s;
        }

        /* --------------------------------- المشاركة ------------------------------ */

        void SharePage()
        {
            if (active == null || string.IsNullOrEmpty(active.Url)) return;
            var url = active.Url;
            var title = active.Title ?? url;
            var encoded = Uri.EscapeDataString(title + " " + url);

            using (var form = new Form())
            {
                form.Text = "مشاركة";
                form.Width = 430;
                form.Height = 240;
                form.StartPosition = FormStartPosition.CenterParent;
                form.RightToLeft = RightToLeft.Yes;
                form.RightToLeftLayout = true;
                form.FormBorderStyle = FormBorderStyle.FixedDialog;
                form.MaximizeBox = false;
                form.MinimizeBox = false;
                form.Font = new Font("Segoe UI", 9.5f);

                var box = new TextBox { Left = 16, Top = 18, Width = 380, Text = url, RightToLeft = RightToLeft.No, ReadOnly = true };
                form.Controls.Add(box);

                var copy = new Button { Text = "انسخ", Left = 16, Top = 60, Width = 86, Height = 34 };
                copy.Click += (s, e) => { try { Clipboard.SetText(url); copy.Text = "اتنسخ"; } catch { } };
                var wa = new Button { Text = "واتساب", Left = 110, Top = 60, Width = 86, Height = 34 };
                wa.Click += (s, e) => OpenExternal("https://wa.me/?text=" + encoded);
                var tg = new Button { Text = "تيليجرام", Left = 204, Top = 60, Width = 86, Height = 34 };
                tg.Click += (s, e) => OpenExternal("https://t.me/share/url?url=" + Uri.EscapeDataString(url) + "&text=" + Uri.EscapeDataString(title));
                var mail = new Button { Text = "بالبريد", Left = 298, Top = 60, Width = 98, Height = 34 };
                mail.Click += (s, e) => OpenExternal("mailto:?subject=" + Uri.EscapeDataString(title) + "&body=" + encoded);
                var close = new Button { Text = "إغلاق", Left = 16, Top = 110, Width = 100, Height = 34, DialogResult = DialogResult.Cancel };

                form.Controls.Add(copy);
                form.Controls.Add(wa);
                form.Controls.Add(tg);
                form.Controls.Add(mail);
                form.Controls.Add(close);
                form.CancelButton = close;
                form.ShowDialog(this);
            }
        }

        void OpenExternal(string url)
        {
            try { System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo(url) { UseShellExecute = true }); } catch { }
        }

        /* -------------------------------- البحث الصوتي ---------------------------- */

        async void VoiceSearch()
        {
            try { await VoiceSearchCore(); }
            catch (Exception ex) { Log.Crash("VoiceSearch", "", ex); }
        }

        async Task VoiceSearchCore()
        {
            try
            {
                var text = await Task.Run(() =>
                {
                    using (var rec = new System.Speech.Recognition.SpeechRecognitionEngine())
                    {
                        rec.SetInputToDefaultAudioDevice();
                        rec.LoadGrammar(new System.Speech.Recognition.DictationGrammar());
                        var res = rec.Recognize(TimeSpan.FromSeconds(7));
                        return res == null ? null : res.Text;
                    }
                });

                if (string.IsNullOrWhiteSpace(text))
                {
                    MessageBox.Show("مسمعتش حاجة. جرّب تاني وقول بحثك بوضوح.", "البحث الصوتي",
                        MessageBoxButtons.OK, MessageBoxIcon.Information);
                    return;
                }
                NavigateActive(SearchUrl(text));
            }
            catch (Exception ex)
            {
                MessageBox.Show(
                    "البحث الصوتي مش متاح على الجهاز ده.\n\n" +
                    "ويندوز محتاج «التعرف على الكلام» متثبت بلغة عربية أو إنجليزية عشان يشتغل.\n\n" +
                    "تفاصيل: " + ex.Message,
                    "البحث الصوتي", MessageBoxButtons.OK, MessageBoxIcon.Warning);
            }
        }

        /* ---------------------------- صلاحيات المواقع ---------------------------- */

        static string OriginOf(string url)
        {
            try
            {
                var u = new Uri(url);
                return u.Scheme + "://" + u.Host;
            }
            catch { return url ?? ""; }
        }

        static string PermissionArabic(CoreWebView2PermissionKind kind)
        {
            switch (kind)
            {
                case CoreWebView2PermissionKind.Camera: return "الكاميرا";
                case CoreWebView2PermissionKind.Microphone: return "المايك";
                case CoreWebView2PermissionKind.Geolocation: return "الموقع الجغرافي";
                case CoreWebView2PermissionKind.Notifications: return "الإشعارات";
                case CoreWebView2PermissionKind.ClipboardRead: return "قراءة الحافظة";
                case CoreWebView2PermissionKind.MultipleAutomaticDownloads: return "تحميل ملفات متعددة";
                case CoreWebView2PermissionKind.OtherSensors: return "حساسات الجهاز";
                default: return kind.ToString();
            }
        }

        void OnPermissionRequested(CoreWebView2 core, CoreWebView2PermissionRequestedEventArgs e)
        {
            var origin = OriginOf(e.Uri);
            var key = origin + "|" + e.PermissionKind;

            if (Store.Data.SitePermissions.TryGetValue(key, out var saved))
            {
                e.State = saved == "allow" ? CoreWebView2PermissionState.Allow : CoreWebView2PermissionState.Deny;
                return;
            }

            var answer = MessageBox.Show(
                origin + " بيطلب " + PermissionArabic(e.PermissionKind) + ".\n\nتسمح؟\n" +
                "(الاختيار ده هيتحفظ للموقع ده)",
                "صلاحية موقع", MessageBoxButtons.YesNo, MessageBoxIcon.Question);

            var allow = answer == DialogResult.Yes;
            e.State = allow ? CoreWebView2PermissionState.Allow : CoreWebView2PermissionState.Deny;
            Store.Data.SitePermissions[key] = allow ? "allow" : "deny";
            Store.Save();
        }

        void ClearSitePermissions()
        {
            if (Store.Data.SitePermissions.Count == 0)
            {
                MessageBox.Show("مفيش صلاحيات محفوظة لسه.", "صلاحيات المواقع",
                    MessageBoxButtons.OK, MessageBoxIcon.Information);
                return;
            }
            var answer = MessageBox.Show("تمسح كل الصلاحيات المحفوظة للمواقع؟", "صلاحيات المواقع",
                MessageBoxButtons.YesNo, MessageBoxIcon.Question);
            if (answer != DialogResult.Yes) return;
            Store.Data.SitePermissions.Clear();
            Store.Save();
        }

        /* --------------------------- استعادة التابات السابقة ---------------------- */

        void SaveSession()
        {
            if (incognito) return;
            try
            {
                Store.Data.LastSession = tabs
                    .Select(t => t.Url)
                    .Where(u => !string.IsNullOrEmpty(u) && u.StartsWith("http"))
                    .Distinct()
                    .Take(30)
                    .ToList();
                Store.Save();
            }
            catch { }
        }

        void RestoreSession()
        {
            var urls = Store.Data.LastSession ?? new List<string>();
            if (urls.Count == 0)
            {
                MessageBox.Show("مفيش تابات محفوظة من آخر مرة.", "استعادة التابات",
                    MessageBoxButtons.OK, MessageBoxIcon.Information);
                return;
            }

            var answer = MessageBox.Show("أفتح " + urls.Count + " تاب من آخر مرة؟", "استعادة التابات",
                MessageBoxButtons.YesNo, MessageBoxIcon.Question);
            if (answer != DialogResult.Yes) return;

            var current = active;
            for (int i = 0; i < urls.Count; i++)
            {
                CreateTab(urls[i]);
            }
            if (current != null && tabs.Count > urls.Count) CloseTab(current);
        }
    }
}
