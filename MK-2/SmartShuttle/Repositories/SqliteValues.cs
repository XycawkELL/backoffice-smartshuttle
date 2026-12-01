using System.Globalization;

namespace SmartShuttle.Repositories;

/// <summary>
/// Konversi nilai SQLite (disimpan sebagai TEXT untuk decimal/DateTime)
/// menjadi tipe C# yang dipakai model.
/// </summary>
public static class SqliteValues
{
    public static string Text(object value) => Convert.ToString(value) ?? string.Empty;

    public static decimal Decimal(object value) =>
        decimal.Parse(Text(value), CultureInfo.InvariantCulture);

    public static DateTime DateTime(object value) =>
        System.DateTime.Parse(Text(value), CultureInfo.InvariantCulture);

    public static string DecimalText(decimal value) => value.ToString(CultureInfo.InvariantCulture);

    public static string DateTimeText(DateTime value) => value.ToString("yyyy-MM-dd HH:mm:ss.FFFFFFF", CultureInfo.InvariantCulture);
}
