package vn.fpoly.simplain.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SanPhamLienKetServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private SanPhamLienKetService service;

    @Test
    void khongCoBangSanPhamThiTraVeKhong() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenReturn(0L);

        assertEquals(0, service.demTheoChatLieuId(1L));

        verify(jdbcTemplate, times(1))
                .queryForObject(anyString(), eq(Long.class), any(Object[].class));
    }

    @Test
    void demSanPhamKhiCotLienKetDaTonTai() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenReturn(1L, 3L);

        assertEquals(3, service.demTheoFormDangId(2L));

        verify(jdbcTemplate, times(2))
                .queryForObject(anyString(), eq(Long.class), any(Object[].class));
    }
}
