package com.jjw.budget;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import org.json.JSONObject;
import java.util.regex.Pattern;

/**
 * 돈이 나간 것 같은 알림(카드사 앱, 승인 문자, 카카오페이·토스 등 간편결제, 은행 앱, 삼성페이)을 대기열에 넣는다.
 * 결제인지, 송금인지, 입금이라 버릴지는 앱 화면(index.html의 parseText)이 판단한다.
 * 카카오톡은 금융 채널(카카오페이, 은행, 카드 등)에서 온 알림만 읽고 친구 대화는 읽지 않는다.
 */
public class CardListener extends NotificationListenerService {
    /** 12,000원 · ₩12,000 · KRW 12,000 · 쉼표가 들어간 금액(은행 문자) */
    private static final Pattern MONEY = Pattern.compile(
            "[0-9][0-9,]{2,}\\s*원|[₩￦]\\s*[0-9]|KRW\\s*[0-9]|[0-9]{1,3}(,[0-9]{3})+");
    private static final Pattern MONEYWORD = Pattern.compile(
            "승인|결제|일시불|할부|체크|신용|사용|송금|보냈|이체|출금|입금|인출|지불|구매|취소|환불|페이|Pay|pay");
    /** 금융 앱 패키지 이름 조각: 은행·카드·간편결제 앱은 키워드가 없어도 넘긴다 */
    private static final Pattern FIN_PKG = Pattern.compile(
            "bank|card|pay|spay|wallet|toss|kakaobank|kbstar|shinhan|wooribank|hanabank|nh\\.|nonghyup|ibk|"
                    + "kbank|sc\\.|scbank|epost|suhyup|kfcc|cu\\.|busanbank|dgb|kjbank|jbbank|knbank|citi|hyundaicard|lottecard|"
                    + "samsungcard|bccard|hanaskcard|naverpay|payco|viva\\.republica");
    private static final Pattern MESSENGER = Pattern.compile("com\\.kakao\\.talk|jp\\.naver\\.line|org\\.telegram");
    private static final Pattern FIN_SENDER = Pattern.compile(
            "페이|뱅크|은행|카드|토스|증권|금고|우체국|농협|신협|수협|Pay|pay|KB|IBK|NH|SC|BC");

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            String pkg = sbn.getPackageName();
            if (pkg.equals(getPackageName())) return;
            Notification n = sbn.getNotification();
            if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
            if ((n.flags & Notification.FLAG_ONGOING_EVENT) != 0) return;
            Bundle e = n.extras;
            if (e == null) return;
            String title = str(e.getCharSequence(Notification.EXTRA_TITLE));
            String body = joinText(e);
            String all = (title.isEmpty() ? "" : title + "\n") + body;
            if (!MONEY.matcher(all).find()) return;

            if (MESSENGER.matcher(pkg).find()) {
                // 메신저는 금융 채널 알림만. 친구 대화 내용은 저장하지 않는다.
                if (!FIN_SENDER.matcher(title).find()) return;
            } else if (!FIN_PKG.matcher(pkg.toLowerCase()).find() && !MONEYWORD.matcher(all).find()) {
                return;
            }

            JSONObject o = new JSONObject();
            o.put("ts", sbn.getPostTime());
            o.put("pkg", pkg);
            o.put("title", title);
            o.put("text", all);
            Pending.add(this, o);
        } catch (Exception ignored) {
        }
    }

    /** 본문은 앱마다 담는 곳이 달라서 big text, text lines(받은편지함 형식), text, sub text를 모두 모은다. */
    private static String joinText(Bundle e) {
        StringBuilder sb = new StringBuilder();
        CharSequence big = e.getCharSequence(Notification.EXTRA_BIG_TEXT);
        CharSequence text = e.getCharSequence(Notification.EXTRA_TEXT);
        if (big != null && big.length() > 0) sb.append(big);
        else if (text != null) sb.append(text);
        CharSequence[] lines = e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if (lines != null) for (CharSequence l : lines) if (l != null && sb.indexOf(l.toString()) < 0) sb.append('\n').append(l);
        CharSequence sub = e.getCharSequence(Notification.EXTRA_SUB_TEXT);
        if (sub != null && sub.length() > 0 && sb.indexOf(sub.toString()) < 0) sb.append('\n').append(sub);
        CharSequence sum = e.getCharSequence(Notification.EXTRA_SUMMARY_TEXT);
        if (sum != null && sum.length() > 0 && sb.indexOf(sum.toString()) < 0) sb.append('\n').append(sum);
        return sb.toString();
    }

    private static String str(CharSequence c) { return c == null ? "" : c.toString(); }
}
