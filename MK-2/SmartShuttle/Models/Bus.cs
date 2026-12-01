namespace SmartShuttle.Models;

public class Bus
{
    public int Id { get; set; }
    public string NamaBus { get; set; } = string.Empty;
    public string NoPlat { get; set; } = string.Empty;
    public int KapasitasKursi { get; set; }

    public List<Jadwal> Jadwals { get; set; } = new();
}
