using System;
using System.IO;
using System.IO.Compression;
using System.Text;
using System.Text.RegularExpressions;

namespace AlgonadyBrowser
{
    /// <summary>عارض DOCX للقراءة فقط: يستخرج النص من word/document.xml ويحوّله HTML آمن.</summary>
    public static class DocxHtml
    {
        public const long MaxBytes = 12L * 1024 * 1024;
        public const long MaxUnzipped = 8L * 1024 * 1024;

        public static string ToHtml(byte[] docx)
        {
            try
            {
                string xml = ReadDocumentXml(docx);
                if (xml == null) return null;

                var sb = new StringBuilder();
                sb.Append("<!doctype html><html lang=\"ar\" dir=\"rtl\"><head><meta charset=\"utf-8\">");
                sb.Append("<style>body{font-family:'Segoe UI',Tahoma,Arial,sans-serif;background:#FAF7F0;");
                sb.Append("color:#12261F;padding:28px 32px;line-height:2;font-size:14.5px;margin:0}");
                sb.Append("h1{font-size:20px;margin:20px 0 10px;color:#0E2A20}h2{font-size:17px;margin:18px 0 8px;color:#0E2A20}");
                sb.Append("p{margin:0 0 12px}li{margin:0 0 6px 22px}");
                sb.Append(".note{margin-top:26px;padding:12px 14px;border-radius:10px;background:#F3EEE2;color:#6B7A73;font-size:12px}");
                sb.Append("</style></head><body>");

                foreach (string para in Regex.Split(xml, "</w:p>"))
                {
                    string text = TextOf(para);
                    if (string.IsNullOrWhiteSpace(text)) continue;
                    string tag = "p";
                    if (para.Contains("Heading1")) tag = "h1";
                    else if (para.Contains("Heading2")) tag = "h2";
                    else if (para.Contains("w:numPr")) tag = "li";
                    sb.Append('<').Append(tag).Append('>').Append(Escape(text)).Append("</").Append(tag).Append('>');
                }
                sb.Append("<div class=\"note\">معاينة للقراءة فقط. التنسيق المعقد (جداول، صور، خطوط مخصصة) ممكن يختلف — ");
                sb.Append("تقدر تنزّل الملف وتفتحه في Word.</div></body></html>");
                return sb.ToString();
            }
            catch { return null; }
        }

        static string ReadDocumentXml(byte[] docx)
        {
            using (var ms = new MemoryStream(docx))
            using (var zip = new ZipArchive(ms, ZipArchiveMode.Read))
            {
                foreach (var entry in zip.Entries)
                {
                    if (!string.Equals(entry.FullName, "word/document.xml", StringComparison.OrdinalIgnoreCase)) continue;
                    if (entry.Length > MaxUnzipped) return null;
                    using (var stream = entry.Open())
                    using (var reader = new StreamReader(stream, Encoding.UTF8))
                    {
                        return reader.ReadToEnd();
                    }
                }
            }
            return null;
        }

        static string TextOf(string paraXml)
        {
            var sb = new StringBuilder();
            foreach (Match m in Regex.Matches(paraXml, "<w:t[^>]*>(.*?)</w:t>", RegexOptions.Singleline))
                sb.Append(m.Groups[1].Value);
            if (paraXml.Contains("<w:br")) sb.Append('\n');
            if (paraXml.Contains("<w:tab")) sb.Append(' ');
            return Unescape(sb.ToString());
        }

        static string Unescape(string s)
        {
            return s.Replace("&lt;", "<").Replace("&gt;", ">").Replace("&quot;", "\"")
                    .Replace("&apos;", "'").Replace("&amp;", "&");
        }

        static string Escape(string s)
        {
            return s.Replace("&", "&amp;").Replace("<", "&lt;").Replace(">", "&gt;");
        }
    }
}
