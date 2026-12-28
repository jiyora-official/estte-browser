package id.bagas.browser;

/**
 * Mode samaran: proses :samaran dengan direktori data WebView sendiri.
 * Riwayat tidak dicatat dan seluruh data sesi dihapus saat sesi berakhir.
 * Ini bukan anonimitas: situs dan jaringan tetap melihat alamat IP perangkat.
 */
public class IncognitoActivity extends MainActivity {
    @Override
    protected int profileIndex() {
        return 0; // 0 = samaran, bukan profil akun
    }
}
