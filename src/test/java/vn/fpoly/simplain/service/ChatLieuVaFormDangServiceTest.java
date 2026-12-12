package vn.fpoly.simplain.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.fpoly.simplain.entity.ChatLieu;
import vn.fpoly.simplain.entity.FormDang;
import vn.fpoly.simplain.repository.ChatLieuRepository;
import vn.fpoly.simplain.repository.FormDangRepository;
import vn.fpoly.simplain.repository.SanPhamRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatLieuVaFormDangServiceTest {

    @Mock
    private ChatLieuRepository chatLieuRepository;

    @Mock
    private FormDangRepository formDangRepository;

    @Mock
    private SanPhamRepository sanPhamRepository;

    @InjectMocks
    private ChatLieuService chatLieuService;

    @InjectMocks
    private FormDangService formDangService;

    @Test
    void khongXoaChatLieuDangDuocSanPhamSuDung() {
        ChatLieu chatLieu = ChatLieu.builder().id(1L).tenChatLieu("Cotton").kichHoat(true).build();
        when(chatLieuRepository.findById(1L)).thenReturn(Optional.of(chatLieu));
        when(sanPhamRepository.countByMaChatLieuId(1L)).thenReturn(1L);

        assertThrows(IllegalStateException.class, () -> chatLieuService.xoa(1L));

        verify(chatLieuRepository, never()).delete(chatLieu);
    }

    @Test
    void khongXoaFormDangDangDuocSanPhamSuDung() {
        FormDang formDang = FormDang.builder().id(2L).tenFormDang("Regular Fit").kichHoat(true).build();
        when(formDangRepository.findById(2L)).thenReturn(Optional.of(formDang));
        when(sanPhamRepository.countByMaFormDangId(2L)).thenReturn(1L);

        assertThrows(IllegalStateException.class, () -> formDangService.xoa(2L));

        verify(formDangRepository, never()).delete(formDang);
    }
}
