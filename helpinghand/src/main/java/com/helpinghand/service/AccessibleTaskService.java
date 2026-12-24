package com.helpinghand.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.common.IdGenerator;
import com.helpinghand.common.LangTags;
import com.helpinghand.dto.AccessiblePublishRequest;
import com.helpinghand.dto.AccessiblePublishResponse;
import com.helpinghand.dto.AccessibleStatusResponse;
import com.helpinghand.entity.RewardTask;
import com.helpinghand.entity.TaskOrder;
import com.helpinghand.mapper.RewardTaskMapper;
import com.helpinghand.mapper.TaskOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 视障人士免登录发布悬赏：
 * <ul>
 *   <li>不要求登录，任务以「匿名求助者」身份进入普通悬赏池，可被正常接单；</li>
 *   <li>发布时生成高熵匿名凭证，仅返回一次；查询状态必须携带凭证，联系方式只对凭证持有人可见；</li>
 *   <li>发布与查询均做基础 IP 限流，防止免登录接口被滥用。</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class AccessibleTaskService {

    /** 匿名任务在列表中的展示名 */
    public static final String ANONYMOUS_PUBLISHER = "匿名求助者";
    public static final String ANONYMOUS_AVATAR = "匿";
    public static final String DEFAULT_CATEGORY = "生活帮助";
    public static final String DEFAULT_COMMUNITY = "阳光社区";
    public static final long POLL_INTERVAL_MS = 3000L;

    private static final int TITLE_MIN = 2;
    private static final int TITLE_MAX = 40;
    private static final int DESC_MIN = 5;
    private static final int DESC_MAX = 500;
    private static final int LOCATION_MAX = 80;
    private static final int CONTACT_MAX = 60;

    private static final int PUBLISH_LIMIT_PER_IP = 5;
    private static final long PUBLISH_WINDOW_MS = 10 * 60 * 1000L;
    private static final int PUBLISH_LIMIT_GLOBAL = 80;
    private static final int QUERY_LIMIT_PER_IP = 240;
    private static final long QUERY_WINDOW_MS = 60 * 1000L;

    private static final Pattern CONTROL = Pattern.compile("[\\u0000-\\u001f\\u007f]");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RewardTaskMapper taskMapper;
    private final TaskOrderMapper orderMapper;
    private final AccessibleRateLimiter rateLimiter;

    /** key = SHA-256(credential)，value = 匿名发布记录（仅内存，与 TokenStore 生命周期一致） */
    private final ConcurrentHashMap<String, AnonymousRecord> credentials = new ConcurrentHashMap<>();

    private static final class AnonymousRecord {
        final String taskId;
        final String contact;

        AnonymousRecord(String taskId, String contact) {
            this.taskId = taskId;
            this.contact = contact;
        }
    }

    public AccessiblePublishResponse publish(AccessiblePublishRequest request, String clientIp) {
        checkRate("publish:ip:" + clientIp, PUBLISH_LIMIT_PER_IP, PUBLISH_WINDOW_MS);
        checkRate("publish:global", PUBLISH_LIMIT_GLOBAL, PUBLISH_WINDOW_MS);
        if (request == null) {
            throw new BusinessException(400, "accessible.titleRequired");
        }

        String title = clean(request.getTitle());
        if (title.isEmpty()) {
            throw new BusinessException(400, "accessible.titleRequired");
        }
        int titleLen = title.codePointCount(0, title.length());
        if (titleLen < TITLE_MIN || titleLen > TITLE_MAX) {
            throw new BusinessException(400, "accessible.titleLength", TITLE_MIN, TITLE_MAX);
        }

        String description = cleanMultiline(request.getDescription());
        if (description.isEmpty()) {
            throw new BusinessException(400, "accessible.descriptionRequired");
        }
        int descLen = description.codePointCount(0, description.length());
        if (descLen < DESC_MIN || descLen > DESC_MAX) {
            throw new BusinessException(400, "accessible.descriptionLength", DESC_MIN, DESC_MAX);
        }

        String location = clean(request.getLocation());
        if (location.isEmpty()) {
            throw new BusinessException(400, "accessible.locationRequired");
        }
        if (location.codePointCount(0, location.length()) > LOCATION_MAX) {
            throw new BusinessException(400, "accessible.locationLength", LOCATION_MAX);
        }

        String urgency = clean(request.getUrgency());
        if (urgency.isEmpty()) {
            urgency = "普通";
        }
        if (!"普通".equals(urgency) && !"紧急".equals(urgency)) {
            throw new BusinessException(400, "accessible.urgencyInvalid");
        }

        String contact = clean(request.getContact());
        if (contact.codePointCount(0, contact.length()) > CONTACT_MAX) {
            throw new BusinessException(400, "accessible.contactTooLong", CONTACT_MAX);
        }

        // 沟通语言：可自填，规范化校验复用 LangTags（最多 5 个，单标签最多 16 字）
        List<String> langTags = LangTags.normalize(request.getLangTags());

        RewardTask task = new RewardTask();
        task.setId(IdGenerator.taskId());
        task.setTitle(title);
        task.setCategory(DEFAULT_CATEGORY);
        task.setLocation(location);
        String community = DEFAULT_COMMUNITY;
        if (location.contains("·")) {
            String prefix = location.substring(0, location.indexOf('·')).trim();
            if (!prefix.isEmpty()) {
                community = prefix;
            }
        }
        task.setCommunity(community);
        task.setDistance("0.3 km");
        task.setReward(BigDecimal.ZERO);
        task.setDeadline("尽快（与帮助者协商）");
        task.setUrgency(urgency);
        task.setPublisher(ANONYMOUS_PUBLISHER);
        task.setPublisherId(null);
        task.setAvatar(ANONYMOUS_AVATAR);
        task.setDescription(description);
        task.setTagsText(DEFAULT_CATEGORY);
        task.setLangTagsText(LangTags.join(langTags));
        task.setStatus("招募中");
        LocalDateTime now = LocalDateTime.now();
        task.setCreatedAt(IdGenerator.minuteText(now));
        task.setCreateTime(now);
        task.setUpdateTime(now);
        taskMapper.insert(task);

        String credential = issueCredential();
        credentials.put(hash(credential), new AnonymousRecord(task.getId(), contact));

        return new AccessiblePublishResponse(
                task.getId(),
                task.getTitle(),
                task.getStatus(),
                credential,
                POLL_INTERVAL_MS,
                "匿名凭证只显示这一次，请勿关闭页面；联系方式不会出现在公开任务列表中。"
        );
    }

    public AccessibleStatusResponse status(String taskId, String credential, String clientIp) {
        checkRate("query:ip:" + clientIp, QUERY_LIMIT_PER_IP, QUERY_WINDOW_MS);
        String id = clean(taskId);
        String cred = credential == null ? "" : credential.trim();
        if (id.isEmpty() || cred.isEmpty()) {
            throw new BusinessException(403, "accessible.invalidCredential");
        }
        AnonymousRecord record = credentials.get(hash(cred));
        if (record == null || !record.taskId.equals(id)) {
            throw new BusinessException(403, "accessible.invalidCredential");
        }
        RewardTask task = taskMapper.selectById(id);
        if (task == null) {
            throw new BusinessException(404, "task.notFound");
        }

        TaskOrder order = orderMapper.selectOne(new LambdaQueryWrapper<TaskOrder>()
                .eq(TaskOrder::getTaskId, id)
                .ne(TaskOrder::getStatus, "已取消")
                .orderByDesc(TaskOrder::getCreateTime)
                .last("LIMIT 1"));

        String status = task.getStatus();
        boolean acceptedByStatus = "进行中".equals(status) || "待处理".equals(status) || "已完成".equals(status);
        boolean accepted = acceptedByStatus || order != null;
        String helperName = order == null || order.getHelper() == null ? "" : order.getHelper();
        String acceptedAt = order == null
                ? ""
                : (order.getCreatedAt() != null && !order.getCreatedAt().isBlank()
                ? order.getCreatedAt()
                : (order.getCreateTime() == null ? "" : IdGenerator.minuteText(order.getCreateTime())));

        // 联系方式只返回给凭证持有人；不放进公开任务表
        return new AccessibleStatusResponse(
                task.getId(),
                task.getTitle(),
                status,
                accepted,
                helperName,
                acceptedAt,
                task.getUrgency(),
                record.contact,
                POLL_INTERVAL_MS
        );
    }

    private void checkRate(String key, int limit, long windowMs) {
        if (!rateLimiter.tryAcquire(key, limit, windowMs)) {
            long retry = rateLimiter.retryAfterSeconds(key, windowMs);
            throw new BusinessException(429, "accessible.rateLimited", retry);
        }
    }

    private static String issueCredential() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] out = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(out.length * 2);
            for (byte b : out) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private static String clean(String raw) {
        if (raw == null) {
            return "";
        }
        String s = CONTROL.matcher(raw).replaceAll(" ");
        return s.replace('\u3000', ' ').trim().replaceAll(" {2,}", " ");
    }

    private static String cleanMultiline(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.replace("\r\n", "\n").replace('\r', '\n');
        s = CONTROL.matcher(s).replaceAll("\n");
        s = s.replace('\u3000', ' ');
        // 去掉首尾空白与连续空行
        s = s.replaceAll("[ \\t]{2,}", " ").replaceAll("\\n{3,}", "\n\n");
        return s.trim();
    }
}