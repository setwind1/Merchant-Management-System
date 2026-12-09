package team1.merchant.infra.sms;

/**
 * 短信发送通道（可替换实现：Mock / 阿里云 / 腾讯云）。
 */
public interface SmsSender {

    /**
     * 发送短信。
     *
     * @param phone   手机号
     * @param content 短信内容
     */
    void send(String phone, String content);
}
