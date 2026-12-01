namespace SmartShuttle.Models;

public class Halte
{
    public int Id { get; set; }
    public string NamaHalte { get; set; } = string.Empty;
    public string Lokasi { get; set; } = string.Empty;
    public int RuteId { get; set; }

    public Rute? Rute { get; set; }
}
