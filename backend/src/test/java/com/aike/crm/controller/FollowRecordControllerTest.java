package com.aike.crm.controller;

import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.Customer;
import com.aike.crm.entity.Project;
import com.aike.crm.entity.FollowRecord;
import com.aike.crm.mapper.CustomerMapper;
import com.aike.crm.mapper.ProjectMapper;
import com.aike.crm.service.FollowRecordService;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FollowRecordControllerTest {
    FollowRecordService service;
    CustomerMapper customers;
    ProjectMapper projects;
    FollowRecordController controller;

    @BeforeEach void setup() {
        service = mock(FollowRecordService.class);
        customers = mock(CustomerMapper.class);
        projects = mock(ProjectMapper.class);
        controller = new FollowRecordController(service, customers, projects);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), FollowRecord.class);
    }

    FollowRecord draft() {
        var row = new FollowRecord(); row.setCustomerId(1L); row.setProjectId(2L); row.setContent("电话跟进"); return row;
    }

    @Test void rejectsCrossCustomerProjectOnCreate() {
        when(customers.selectById(1L)).thenReturn(new Customer());
        var project = new Project(); project.setCustomerId(3L);
        when(projects.selectById(2L)).thenReturn(project);
        assertThrows(BusinessException.class, () -> controller.create(draft()));
        verifyNoInteractions(service);
    }

    @Test void rejectsMissingCustomerOnUpdate() {
        when(service.getById(4L)).thenReturn(new FollowRecord());
        assertThrows(BusinessException.class, () -> controller.update(4L, draft()));
        verify(service, never()).updateById(any(FollowRecord.class));
    }

    @Test void rejectsCrossCustomerProjectOnUpdate() {
        when(service.getById(4L)).thenReturn(new FollowRecord());
        when(customers.selectById(1L)).thenReturn(new Customer());
        var project = new Project(); project.setCustomerId(3L);
        when(projects.selectById(2L)).thenReturn(project);
        assertThrows(BusinessException.class, () -> controller.update(4L, draft()));
        verify(service, never()).updateById(any(FollowRecord.class));
    }

    @Test void permitsCustomerOnlyFollowupAndClearedSchedule() {
        var row = draft(); row.setProjectId(null); row.setNextFollowTime(null);
        when(customers.selectById(1L)).thenReturn(new Customer());
        when(service.getById(4L)).thenReturn(new FollowRecord());
        controller.update(4L, row);
        verify(service).updateById(row);
        assertNull(row.getProjectId()); assertNull(row.getNextFollowTime());
        // Verify generated update SQL retains both nullable assignments.
        String sql = TableInfoHelper.getTableInfo(FollowRecord.class).getAllSqlSet(false, "et.");
        for (String property : new String[]{"projectId", "nextFollowTime"}) {
            assertFalse(sql.contains("test=\"et." + property + " != null\""), sql);
            assertTrue(sql.contains("#{et." + property + "}"), sql);
        }
    }

    @Test void validatesPaginationAndFilter() {
        assertThrows(BusinessException.class, () -> controller.list(0,10,null,null,null,null,null,null));
        assertThrows(BusinessException.class, () -> controller.list(1,101,null,null,null,null,null,null));
        assertThrows(BusinessException.class, () -> controller.list(1,10,null,null,null,null,null,"bad"));
        verifyNoInteractions(service);
    }

    @Test void todayUsesHalfOpenDayAndExcludesFinishedResults() {
        var now = LocalDateTime.of(2026,10,13,14,30);
        var q = new LambdaQueryWrapper<FollowRecord>();
        FollowRecordController.applyDueFilter(q,"today",now);
        String sql = q.getSqlSegment();
        assertTrue(sql.contains("next_follow_time >="),sql);
        assertTrue(sql.contains("next_follow_time <"),sql);
        assertTrue(sql.contains("result IS NULL OR result NOT IN"),sql);
        var values=q.getParamNameValuePairs().values();
        assertTrue(values.contains(now.toLocalDate().atStartOfDay()));
        assertTrue(values.contains(now.toLocalDate().plusDays(1).atStartOfDay()));
        assertTrue(values.contains("已成交")); assertTrue(values.contains("无效"));
    }

    @Test void overdueFutureAndUnscheduledHaveDistinctConditions() {
        var now = LocalDateTime.of(2026,10,13,14,30);
        for (String status : new String[]{"overdue","upcoming","unscheduled"}) {
            var q = new LambdaQueryWrapper<FollowRecord>();
            FollowRecordController.applyDueFilter(q,status,now);
            var sql=q.getSqlSegment();
            if (status.equals("overdue")) {
                assertTrue(sql.contains("next_follow_time <"));
                assertTrue(q.getParamNameValuePairs().containsValue(now));
            } else if (status.equals("upcoming")) {
                assertTrue(sql.contains("next_follow_time >="));
                assertTrue(q.getParamNameValuePairs().containsValue(now.toLocalDate().plusDays(1).atStartOfDay()));
            } else assertTrue(sql.contains("next_follow_time IS NULL"));
        }
    }

    @Test void allRetainsHistoricalRecords() {
        var q = new LambdaQueryWrapper<FollowRecord>();
        FollowRecordController.applyDueFilter(q,"",LocalDateTime.now());
        assertEquals("",q.getSqlSegment());
    }
}
