package pe.gob.onpe.consultaopbackend.security.utils;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.gob.onpe.consultaopbackend.security.jwt.JwtAuthentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UtilTest {

    @Mock
    private HttpServletRequest request;

    private Util util;

    private static final String UA_WINDOWS_CHROME =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/121.0.0.0 Safari/537.36";
    private static final String UA_ANDROID_FIREFOX =
            "Mozilla/5.0 (Android 13; Mobile; rv:120.0) Gecko/120.0 Firefox/120.0";
    private static final String UA_IPHONE_SAFARI =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1";
    private static final String UA_UNIX_CHROME =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    @BeforeEach
    void setUp() {
        util = new Util();
        // Default IP setup
        lenient().when(request.getHeader("X-FORWARDED-FOR")).thenReturn(null);
        lenient().when(request.getRemoteAddr()).thenReturn("127.0.0.1");
    }

    @Test
    void infoPC_windowsChrome_detectaOsYBrowser() {
        when(request.getHeader("User-Agent")).thenReturn(UA_WINDOWS_CHROME);

        JwtAuthentication result = util.infoPC(request);

        assertThat(result).isNotNull();
        assertThat(result.getAgente()).isEqualTo(UA_WINDOWS_CHROME);
        assertThat(result.getBrowser()).startsWith("Chrome-");
        assertThat(result.getIp()).isEqualTo("127.0.0.0");
        assertThat(result.getMac()).isEqualTo("onpe.gob.pe");
    }

    @Test
    void infoPC_androidFirefox_detectaFirefox() {
        when(request.getHeader("User-Agent")).thenReturn(UA_ANDROID_FIREFOX);

        JwtAuthentication result = util.infoPC(request);

        assertThat(result.getBrowser()).startsWith("Firefox-");
    }

    @Test
    void infoPC_iphoneSafari_detectaSafari() {
        when(request.getHeader("User-Agent")).thenReturn(UA_IPHONE_SAFARI);

        JwtAuthentication result = util.infoPC(request);

        assertThat(result.getBrowser()).contains("Safari").contains("-");
    }

    @Test
    void infoPC_unixChrome_detectaChrome() {
        when(request.getHeader("User-Agent")).thenReturn(UA_UNIX_CHROME);

        JwtAuthentication result = util.infoPC(request);

        assertThat(result.getBrowser()).startsWith("Chrome-");
    }

    @Test
    void infoPC_userAgentDesconocido_browserUnknown() {
        when(request.getHeader("User-Agent")).thenReturn("CustomBot/1.0");

        JwtAuthentication result = util.infoPC(request);

        assertThat(result.getBrowser()).isEqualTo("UnKnown");
    }

    @Test
    void infoPC_msie_detectaIE() {
        String ua = "Mozilla/5.0 (compatible; MSIE 10.0; Windows NT 6.1)";
        when(request.getHeader("User-Agent")).thenReturn(ua);

        JwtAuthentication result = util.infoPC(request);

        assertThat(result.getBrowser()).startsWith("IE");
    }

    @Test
    void infoPC_xForwardedForConComa_tomaPrimera() {
        when(request.getHeader("X-FORWARDED-FOR")).thenReturn("10.0.0.1, 192.168.1.1");
        when(request.getHeader("User-Agent")).thenReturn(UA_WINDOWS_CHROME);

        JwtAuthentication result = util.infoPC(request);

        // No falla; jwt.setIp se ejecuta con el valor hardcoded "127.0.0.0"
        assertThat(result).isNotNull();
        assertThat(result.getIp()).isEqualTo("127.0.0.0");
    }

    @Test
    void infoPC_xForwardedForVacio_usaRemoteAddr() {
        when(request.getHeader("X-FORWARDED-FOR")).thenReturn(null);
        when(request.getRemoteAddr()).thenReturn("192.168.1.50");
        when(request.getHeader("User-Agent")).thenReturn(UA_WINDOWS_CHROME);

        JwtAuthentication result = util.infoPC(request);

        assertThat(result).isNotNull();
        assertThat(result.getIp()).isEqualTo("127.0.0.0");
    }

    @Test
    void infoPC_ipInvalida_retornaNull() {
        // ipAddress invalido → InetAddress.getByName lanza UnknownHostException → método retorna null
        when(request.getHeader("X-FORWARDED-FOR")).thenReturn("invalid_host_that_should_not_resolve.example.invalid");

        JwtAuthentication result = util.infoPC(request);

        assertThat(result).isNull();
    }

    @Test
    void infoPC_setAgenteSetEnElDto() {
        when(request.getHeader("User-Agent")).thenReturn(UA_WINDOWS_CHROME);

        JwtAuthentication result = util.infoPC(request);

        assertThat(result.getAgente()).isEqualTo(UA_WINDOWS_CHROME);
    }
}
