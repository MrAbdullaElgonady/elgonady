using System;
using System.IO;

namespace ElgonadySetup
{
    /// <summary>سجل بسيط في %TEMP% عشان أي فشل يبان في البناء الآلي.</summary>
    public static class Log
    {
        public static string Path_ = System.IO.Path.Combine(System.IO.Path.GetTempPath(), "elgonady-setup.log");

        public static void Write(string message)
        {
            try
            {
                File.AppendAllText(Path_, DateTime.Now.ToString("s") + "  " + message + Environment.NewLine);
            }
            catch { }
        }
    }
}
