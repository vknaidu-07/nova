namespace Nova.Desktop;

internal static class Program
{
    [STAThread]
    private static void Main()
    {
        ApplicationConfiguration.Initialize();
        NovaDesign.LoadFonts();
        Application.Run(new CompanionForm());
    }
}
