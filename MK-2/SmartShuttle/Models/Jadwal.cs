namespace SmartShuttle.Models;

public class Jadwal
{
    public int Id { get; set; }
    public int BusId { get; set; }
    public Bus? Bus { get; set; }

    public int RuteId { get; set; }
    public Rute? Rute { get; set; }

    public string JamBerangkat { get; set; } = string.Empty;
    public string JamTiba { get; set; } = string.Empty;
    public decimal HargaTiket { get; set; }
    public int KursiTersedia { get; set; }

    public List<Tiket> Tikets { get; set; } = new();
}
