package com.aike.crm;
import com.aike.crm.service.QuoteLifecycleService;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class QuoteLifecycleTest {
    private final LocalDate today=LocalDate.of(2026,10,15);
    private BigDecimal n(String s){return new BigDecimal(s);}
    @Test void partialDepositAndFutureBalance(){
        var s=QuoteLifecycleService.allocate(n("1000"),n("300"),n("100"),today.minusDays(1),today.plusDays(1),today);
        assertEquals(n("200"),s.get(0).get("outstanding"));assertEquals("已逾期",s.get(0).get("status"));
        assertEquals(n("700"),s.get(1).get("outstanding"));assertEquals("待收款",s.get(1).get("status"));
    }
    @Test void receiptFlowsToBalanceWithoutDoubleCounting(){
        var s=QuoteLifecycleService.allocate(n("1000"),n("300"),n("400"),today,today,today);
        assertEquals(n("300"),s.get(0).get("paid"));assertEquals(n("100"),s.get(1).get("paid"));
        assertEquals("已收齐",s.get(0).get("status"));assertEquals("待收款",s.get(1).get("status"));
    }
    @Test void overpaymentDoesNotCreateNegativeBalances(){
        var s=QuoteLifecycleService.allocate(n("1000"),n("300"),n("1200"),today,today,today);
        assertEquals(n("0"),s.get(1).get("outstanding"));assertEquals(n("700"),s.get(1).get("paid"));
    }
    @Test void zeroDepositAndRefundedReceipt(){
        var s=QuoteLifecycleService.allocate(n("1000"),n("0"),n("0"),today.minusDays(1),today.minusDays(1),today);
        assertEquals("已收齐",s.get(0).get("status"));assertEquals("已逾期",s.get(1).get("status"));
    }
    @Test void dueTodayIsNotOverdue(){
        var s=QuoteLifecycleService.allocate(n("1000.01"),n("300.01"),n("300.02"),today,today,today);
        assertEquals(n("0.01"),s.get(1).get("paid"));assertEquals(n("699.99"),s.get(1).get("outstanding"));
        assertEquals("待收款",s.get(1).get("status"));
    }
}
