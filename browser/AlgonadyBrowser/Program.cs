using System;
using System.Windows.Forms;

namespace AlgonadyBrowser
{
    internal static class Program
    {
        [STAThread]
        static void Main(string[] args)
        {
            ApplicationConfiguration.Initialize();
            Store.Load();

            string startupUrl = null;
            foreach (var a in args)
            {
                if (!string.IsNullOrEmpty(a) && (a.StartsWith("http://") || a.StartsWith("https://")))
                {
                    startupUrl = a;
                    break;
                }
            }

            Application.Run(new MainForm(startupUrl));
        }
    }
}
