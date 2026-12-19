package vn.fpoly.simplain.chatbot;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Một lượt tin nhắn trước đó trong cuộc hội thoại gửi lên làm ngữ cảnh ngắn hạn.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Tin nhắn lịch sử hội thoại giữa khách và trợ lý")
public class ChatbotHistoryMessage {

    @Schema(description = "Vai trò gửi tin: user hoặc assistant", example = "user")
    @NotBlank(message = "Vai trò tin nhắn lịch sử không được trống")
    private String role;

    @Schema(description = "Nội dung tin nhắn", example = "Tôi cao 1m72 nặng 68kg mặc áo polo size nào?")
    @NotBlank(message = "Nội dung tin nhắn lịch sử không được trống")
    @Size(max = 600, message = "Tin nhắn lịch sử tối đa 600 ký tự")
    private String content;
}
