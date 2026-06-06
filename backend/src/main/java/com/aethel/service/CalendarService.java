package com.aethel.service;

import com.aethel.entity.Plan;
import com.aethel.entity.PlanPhase;
import com.aethel.entity.PlanTask;
import com.aethel.entity.Todo;
import com.aethel.entity.UserProfile;
import com.aethel.mapper.PlanMapper;
import com.aethel.mapper.PlanPhaseMapper;
import com.aethel.mapper.PlanTaskMapper;
import com.aethel.mapper.TodoMapper;
import com.aethel.mapper.UserProfileMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class CalendarService {

    private final PlanMapper planMapper;
    private final PlanPhaseMapper planPhaseMapper;
    private final PlanTaskMapper planTaskMapper;
    private final TodoMapper todoMapper;
    private final UserProfileMapper userProfileMapper;

    public Map<String, Object> getCalendarPhases() {
        String userId = getCurrentUserId();

        List<Plan> plans = planMapper.findByUserIdAndStatus(userId, "active");
        if (plans.isEmpty()) {
            return Map.of("phases", List.of(), "milestones", List.of(), "daily_tasks", List.of());
        }
        Plan activePlan = plans.get(0);
        List<PlanPhase> phases = planPhaseMapper.findByPlanId(activePlan.getPlanId());

        List<Map<String, Object>> phaseList = new ArrayList<>();
        for (PlanPhase phase : phases) {
            List<PlanTask> tasks = planTaskMapper.findByPhaseId(phase.getPhaseId());
            long totalTasks = tasks.size();
            long completedTasks = tasks.stream().filter(t -> Boolean.TRUE.equals(t.getCompleted())).count();

            Map<String, Object> phaseData = new LinkedHashMap<>();
            phaseData.put("phase_id", phase.getPhaseId());
            phaseData.put("name", phase.getName());
            phaseData.put("start_date", phase.getStartDate() != null ? phase.getStartDate().toString() : "");
            phaseData.put("end_date", phase.getEndDate() != null ? phase.getEndDate().toString() : "");
            phaseData.put("progress", phase.getProgress() != null ? phase.getProgress().doubleValue() : 0.0);

            Map<String, Object> taskCompletion = new LinkedHashMap<>();
            taskCompletion.put("total", totalTasks);
            taskCompletion.put("completed", completedTasks);
            phaseData.put("task_completion", taskCompletion);

            phaseList.add(phaseData);
        }

        List<Map<String, Object>> milestones = new ArrayList<>();
        List<PlanTask> allTasks = planTaskMapper.findByPlanId(activePlan.getPlanId());
        for (PlanTask task : allTasks) {
            if ("milestone".equals(task.getType())) {
                PlanPhase phase = phases.stream()
                        .filter(p -> p.getPhaseId().equals(task.getPhaseId()))
                        .findFirst().orElse(null);
                if (phase != null && phase.getStartDate() != null) {
                    Map<String, Object> milestone = new LinkedHashMap<>();
                    milestone.put("date", phase.getStartDate().toString());
                    milestone.put("title", task.getTitle());
                    milestone.put("description", phase.getName() + " - " + task.getTitle());
                    milestone.put("type", "plan");
                    milestones.add(milestone);
                }
            }
        }

        // v2.0 P2: 系统内置关键节点（根据用户目标自动检测）
        List<Map<String, Object>> keyDates = generatePresetKeyDates(userId, activePlan);
        milestones.addAll(keyDates);

        LocalDate startDate = phases.stream()
                .map(PlanPhase::getStartDate)
                .filter(Objects::nonNull)
                .min(LocalDate::compareTo)
                .orElse(LocalDate.now().minusDays(7));
        LocalDate endDate = phases.stream()
                .map(PlanPhase::getEndDate)
                .filter(Objects::nonNull)
                .max(LocalDate::compareTo)
                .orElse(LocalDate.now().plusDays(30));

        // v2.0: 查询日期范围内所有 Todo 明细并逐日分组
        List<Todo> allTodos = todoMapper.findByUserIdAndDueDateBetween(userId, startDate, endDate);
        Map<LocalDate, List<Todo>> todosByDate = allTodos.stream()
                .filter(t -> t.getDueDate() != null)
                .collect(java.util.stream.Collectors.groupingBy(Todo::getDueDate));

        List<Map<String, Object>> dailyTasks = new ArrayList<>();
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            List<Todo> dayTodos = todosByDate.getOrDefault(date, Collections.emptyList());
            long total = dayTodos.size();
            long completed = dayTodos.stream()
                    .filter(t -> "completed".equals(t.getStatus()))
                    .count();

            List<Map<String, Object>> items = dayTodos.stream().map(t -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("todo_id", t.getTodoId());
                item.put("title", t.getTitle());
                item.put("completed", "completed".equals(t.getStatus()));
                return item;
            }).toList();

            Map<String, Object> dayItem = new LinkedHashMap<>();
            dayItem.put("date", date.toString());
            dayItem.put("completed", completed);
            dayItem.put("total", total);
            dayItem.put("items", items);
            dailyTasks.add(dayItem);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("phases", phaseList);
        data.put("milestones", milestones);
        data.put("daily_tasks", dailyTasks);
        return data;
    }

        /**
     * v2.0 P2: 根据用户目标生成系统内置关键节点。
     * <p>检测目标中的关键词（如"考研"），预置考研重要时间节点。</p>
     */
    private List<Map<String, Object>> generatePresetKeyDates(String userId, Plan plan) {
        List<Map<String, Object>> keyDates = new ArrayList<>();
        String goal = plan.getGoal() != null ? plan.getGoal().toLowerCase() : "";

        // 检测是否为考研目标
        boolean isExamPrep = goal.contains("考研") || goal.contains("研究生")
                || goal.contains("11408") || goal.contains("408")
                || (plan.getCurrentLevel() != null && plan.getCurrentLevel().contains("考研"));

        // 检测用户画像中的目标院校信息
        String targetSchool = null;
        try {
            UserProfile profile = userProfileMapper.findByUserId(userId);
            if (profile != null && profile.getTargetSchool() != null) {
                targetSchool = profile.getTargetSchool();
            }
        } catch (Exception e) {
            // 忽略
        }

        if (isExamPrep) {
            int currentYear = LocalDate.now().getYear();
            int examYear = LocalDate.now().getMonthValue() >= 9 ? currentYear + 1 : currentYear;

            // 考研报名（9月）
            keyDates.add(createKeyDate(
                    LocalDate.of(examYear - 1, 9, 24),
                    "📋 考研预报名" + (targetSchool != null ? " - " + targetSchool : ""),
                    "预报名阶段，登录研招网填写报名信息",
                    "exam"));

            keyDates.add(createKeyDate(
                    LocalDate.of(examYear - 1, 10, 5),
                    "📋 考研正式报名",
                    "正式报名阶段，确认报考院校和专业",
                    "exam"));

            // 网上确认（11月）
            keyDates.add(createKeyDate(
                    LocalDate.of(examYear - 1, 11, 1),
                    "✅ 网上确认",
                    "上传照片、学历证明等材料，完成报名确认",
                    "exam"));

            // 准考证打印（12月）
            keyDates.add(createKeyDate(
                    LocalDate.of(examYear - 1, 12, 11),
                    "🖨️ 打印准考证",
                    "登录研招网下载打印准考证，建议多打印几份",
                    "exam"));

            // 初试（12月倒数第二个周末）
            LocalDate christmas = LocalDate.of(examYear - 1, 12, 25);
            int dayOfWeek = christmas.getDayOfWeek().getValue(); // 周一=1, 周日=7
            LocalDate examSaturday = christmas.minusDays(dayOfWeek == 7 ? 5 : dayOfWeek + 1);
            keyDates.add(createKeyDate(
                    examSaturday,
                    "🎯 考研初试 Day 1",
                    "上午：思想政治理论(8:30-11:30) | 下午：外国语(14:00-17:00)",
                    "exam"));
            keyDates.add(createKeyDate(
                    examSaturday.plusDays(1),
                    "🎯 考研初试 Day 2",
                    "上午：业务课一(8:30-11:30) | 下午：业务课二(14:00-17:00)",
                    "exam"));

            // 初试成绩公布（2月下旬）
            keyDates.add(createKeyDate(
                    LocalDate.of(examYear, 2, 21),
                    "📊 初试成绩公布",
                    "查询初试成绩，准备复试或调剂",
                    "exam"));

            // 国家线公布（3月中旬）
            keyDates.add(createKeyDate(
                    LocalDate.of(examYear, 3, 10),
                    "📊 国家线公布",
                    "关注各科分数线，判断是否需要调剂",
                    "exam"));
        }

        // 阶段过渡节点（从已有阶段计算）
        for (PlanPhase phase : planPhaseMapper.findByPlanId(plan.getPlanId())) {
            if (phase.getEndDate() != null && phase.getStartDate() != null) {
                // 阶段结束前3天标记为过渡提醒
                LocalDate transitionDate = phase.getEndDate().minusDays(3);
                if (!transitionDate.isBefore(LocalDate.now())) {
                    keyDates.add(createKeyDate(
                            transitionDate,
                            "🔄 " + phase.getName() + " 即将结束",
                            "当前阶段即将结束，请做好进入下一阶段的准备",
                            "transition"));
                }
            }
        }

        // 按日期排序
        keyDates.sort((a, b) -> a.get("date").toString().compareTo(b.get("date").toString()));
        return keyDates;
    }

    private Map<String, Object> createKeyDate(LocalDate date, String title, String description, String type) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("date", date.toString());
        item.put("title", title);
        item.put("description", description);
        item.put("type", type);
        return item;
    }

    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}