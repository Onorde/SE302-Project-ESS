using System;
using System.IO;
using System.IO.Compression;
using System.Reflection;
using System.Windows.Forms;

class Setup {
    [STAThread]
    static void Main() {
        string dest = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                                   "Programs", "ExamScheduler");
        if (MessageBox.Show("Install Exam Scheduler and its manual in\n" + dest + "\nand create a desktop shortcut?",
            "Exam Scheduler",MessageBoxButtons.OKCancel) != DialogResult.OK) return;
        try {
            if (Directory.Exists(dest)) {
                MessageBox.Show("Installation folder already exists. Move it before reinstalling.");
                return;
            }
            string stage = dest + "-" + Guid.NewGuid();
            using (var stream = Assembly.GetExecutingAssembly().GetManifestResourceStream("app.zip"))
            using (var zip = new ZipArchive(stream)) zip.ExtractToDirectory(stage);
            Directory.Move(stage,dest);
            dynamic shell = Activator.CreateInstance(Type.GetTypeFromProgID("WScript.Shell"));
            dynamic link = shell.CreateShortcut(Path.Combine(Environment.GetFolderPath(
                Environment.SpecialFolder.DesktopDirectory),"Exam Scheduler.lnk"));
            link.TargetPath = Path.Combine(dest,"ExamScheduler.exe");
            link.WorkingDirectory = dest;
            link.Save();
            MessageBox.Show("Installed. Open Exam Scheduler from your desktop. Press F1 for help.");
        } catch (Exception e) { MessageBox.Show(e.Message,"Setup error"); }
    }
}
