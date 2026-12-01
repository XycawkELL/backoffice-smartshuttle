namespace SmartShuttle.Models;

public class Tiket
{
    public int Id { get; set; }
    public int JadwalId { get; set; }
    public Jadwal? Jadwal { get; set; }

    public string KodeTiket { get; set; } = string.Empty;
    public string NamaPenumpang { get; set; } = string.Empty;
    public int JumlahKursi { get; set; }
    public decimal TotalBayar { get; set; }
    public DateTime TanggalPesan { get; set; } = DateTime.Now;
}
