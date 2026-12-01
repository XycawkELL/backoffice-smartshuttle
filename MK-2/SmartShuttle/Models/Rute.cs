namespace SmartShuttle.Models;

public class Rute
{
    public int Id { get; set; }
    public string Asal { get; set; } = string.Empty;
    public string Tujuan { get; set; } = string.Empty;
    public int JarakKm { get; set; }
    public decimal TarifDasar { get; set; }

    public List<Halte> Haltes { get; set; } = new();
    public List<Jadwal> Jadwals { get; set; } = new();
}
