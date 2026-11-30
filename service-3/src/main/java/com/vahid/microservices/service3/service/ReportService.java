package com.vahid.microservices.service3.service;

import com.vahid.microservices.service3.client.ServiceClient;
import com.vahid.microservices.service3.model.MessageDto;
import com.vahid.microservices.service3.model.Report;
import com.vahid.microservices.service3.model.ServiceStats;
import org.springframework.stereotype.Service;

import java.util.List;

// گزارش‌ساز: دو تماس REST هم‌زمان می‌زند و نتیجه را ترکیب می‌کند
// «هم‌زمان» (sync) یعنی: تا جواب سرویس ۱ نیاید، سراغ سرویس ۲ نمی‌رویم،
// و تا هر دو جواب نیایند، گزارش برنمی‌گردد — برعکس RabbitMQ در درس ۲
// که سرویس ۱ اصلاً منتظر نمی‌ماند. همین تفاوت، درس اصلی این سرویس است.
@Service
public class ReportService {

    private final ServiceClient serviceClient;

    public ReportService(ServiceClient serviceClient) {
        this.serviceClient = serviceClient;
    }

    public Report buildReport() {
        List<MessageDto> messages = serviceClient.getMessages();
        ServiceStats stats = serviceClient.getStats();

        long totalMessages = messages.size();
        long totalWords = messages.stream().mapToLong(MessageDto::wordCount).sum();
        double averageWords = totalMessages == 0 ? 0 : (double) totalWords / totalMessages;

        long processedMessages = stats == null ? 0 : stats.totalMessages();
        // پیام‌های ناموفق را از وضعیت‌های سرویس ۱ می‌شماریم — سرویس ۲ آن‌ها را
        // ذخیره نکرده، پس در آمار سرویس ۲ نیستند؛ فقط اینجا دیده می‌شوند.
        long failedMessages = messages.stream()
                .filter(m -> "FAILED".equals(m.status()))
                .count();
        boolean inSync = totalMessages == processedMessages;

        return new Report(totalMessages, totalWords, averageWords, processedMessages, failedMessages, inSync, messages);
    }
}
