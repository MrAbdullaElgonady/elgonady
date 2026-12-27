using System;
using System.Drawing;
using System.IO;
using System.Net.Http;
using System.Threading.Tasks;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

namespace AlgonadyBrowser
{
    /// <summary>
    /// معاينة مستندات معزولة: نافذة منفصلة، بروفايل WebView2 خاص، بدون كوكيز التصفح،
    /// وبدون أي تصفح — الصفحة الوحيدة المسموحة هي نص المستند نفسه.
    /// </summary>
    public class DocPreviewForm : Form
    {
        readonly string url;
        WebView2 view;
        Label status;

        public DocPreviewForm(string url)
        {
            this.url = url;
            Text = "معاينة المستند";
            Width = 900; Height = 760;
            StartPosition = FormStartPosition.CenterScreen;
            RightToLeft = RightToLeft.Yes;
            RightToLeftLayout = true;
            BackColor = Color.FromArgb(250, 247, 240);
            Font = new Font("Segoe UI", 9.5f);
            ShowIcon = false;

            status = new Label
            {
                Dock = DockStyle.Fill,
                Text = "بجهّز المعاينة…",
                TextAlign = ContentAlignment.MiddleCenter,
                ForeColor = Color.FromArgb(107, 122, 115)
            };
            Controls.Add(status);
            Shown += async (s, e) => await LoadDocAsync();
        }

        async Task LoadDocAsync()
        {
            try
            {
                byte[] bytes;
                using (var http = new HttpClient { Timeout = TimeSpan.FromSeconds(30) })
                {
                    http.DefaultRequestHeaders.UserAgent.ParseAdd("Mozilla/5.0");
                    using (var resp = await http.GetAsync(url, HttpCompletionOption.ResponseHeadersRead))
                    {
                        if (!resp.IsSuccessStatusCode) { Fail("مش قادر أنزّل الملف."); return; }
                        if (resp.Content.Headers.ContentLength > DocxHtml.MaxBytes) { Fail("الملف أكبر من الحد المسموح (١٢ ميجا)."); return; }
                        bytes = await resp.Content.ReadAsByteArrayAsync();
                        if (bytes.Length > DocxHtml.MaxBytes) { Fail("الملف أكبر من الحد المسموح (١٢ ميجا)."); return; }
                    }
                }

                string html = DocxHtml.ToHtml(bytes);
                if (html == null) { Fail("مش قادر أعرض الملف — ممكن يكون تالف أو محمي. جرّب تنزّله وتفتحه في Word."); return; }

                var env = await CoreWebView2Environment.CreateAsync(null,
                    Path.Combine(Store.Dir, "PreviewProfile"));
                view = new WebView2 { Dock = DockStyle.Fill };
                Controls.Remove(status);
                Controls.Add(view);

                await view.EnsureCoreWebView2Async(env);
                var core = view.CoreWebView2;
                core.Settings.AreDefaultContextMenusEnabled = false;
                core.Settings.AreDevToolsEnabled = false;
                core.Settings.IsStatusBarEnabled = false;
                core.Settings.AreBrowserAcceleratorKeysEnabled = false;
                core.Settings.IsScriptEnabled = false;          // المستند نص، مفيش سكربت
                core.Settings.IsWebMessageEnabled = false;
                core.Settings.AreHostObjectsAllowed = false;
                core.Settings.IsPasswordAutosaveEnabled = false;
                core.Settings.IsGeneralAutofillEnabled = false;
                core.NavigationStarting += (s, e) =>
                {
                    if (!e.Uri.StartsWith("data:", StringComparison.OrdinalIgnoreCase)) e.Cancel = true;
                };
                core.NewWindowRequested += (s, e) => { e.Handled = true; };
                core.NavigateToString(html);
            }
            catch (Exception ex)
            {
                Log.Exception("docx-preview", ex);
                Fail("حصلت مشكلة وانا بجهّز المعاينة. جرّب تنزّل الملف وتفتحه في Word.");
            }
        }

        void Fail(string message)
        {
            try
            {
                if (view != null) { Controls.Remove(view); view.Dispose(); view = null; }
                status.Text = message;
                if (!Controls.Contains(status)) Controls.Add(status);
                status.BringToFront();
            }
            catch { }
        }

        protected override void OnFormClosed(FormClosedEventArgs e)
        {
            try { view?.Dispose(); } catch { }
            base.OnFormClosed(e);
        }
    }
}
