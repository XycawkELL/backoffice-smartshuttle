namespace SmartShuttle;

public static class Konsol
{
    public static void Bersihkan()
    {
        try
        {
            Console.Clear();
        }
        catch (IOException)
        {
            // Output sedang di-redirect (pipe/log). Lewati clear agar aplikasi tetap jalan.
        }
    }

    public static string Baca(string prompt)
    {
        Console.Write(prompt);
        return Console.ReadLine() ?? string.Empty;
    }

    public static int BacaInt(string prompt)
    {
        while (true)
        {
            if (int.TryParse(Baca(prompt), out int nilai))
                return nilai;

            Console.WriteLine("Input harus berupa angka. Coba lagi.");
        }
    }

    public static decimal BacaDecimal(string prompt)
    {
        while (true)
        {
            string teks = Baca(prompt).Replace(",", ".");
            if (decimal.TryParse(teks, out decimal nilai))
                return nilai;

            Console.WriteLine("Input harus berupa angka. Coba lagi.");
        }
    }

    public static void Jeda()
    {
        Console.WriteLine("\nTekan Enter untuk melanjutkan...");
        Console.ReadLine();
    }
}
