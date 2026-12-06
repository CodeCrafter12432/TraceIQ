
package com.traceiq.api.investigation.parser;

import com.traceiq.api.investigation.model.LogStackFrame;
import com.traceiq.api.investigation.model.ParsedLog;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LogParserTest {

    private LogParser logParser;

    @BeforeEach
    void setUp() {
        logParser = new LogParser();
    }

    @Test
    void shouldExtractExceptionType() {

        String logs = """
                java.lang.NullPointerException
                """;

        ParsedLog result = logParser.parse(logs);

        assertEquals(
                "java.lang.NullPointerException",
                result.exceptionType()
        );
    }

    @Test
    void shouldExtractExceptionMessage() {

        String logs = """
                java.lang.IllegalArgumentException: Invalid account number
                """;

        ParsedLog result = logParser.parse(logs);

        assertEquals(
                "Invalid account number",
                result.exceptionMessage()
        );
    }

    @Test
    void shouldExtractSingleStackFrame() {

        String logs = """
                java.lang.NullPointerException
                    at com.bank.service.PaymentService.processPayment(PaymentService.java:87)
                """;

        ParsedLog result = logParser.parse(logs);

        assertEquals(1, result.stackFrames().size());

        LogStackFrame frame =
                result.stackFrames().get(0);

        assertEquals(
                "com.bank.service.PaymentService",
                frame.className()
        );

        assertEquals(
                "processPayment",
                frame.methodName()
        );

        assertEquals(
                "PaymentService.java",
                frame.fileName()
        );

        assertEquals(87, frame.lineNumber());
    }

    @Test
    void shouldExtractMultipleStackFrames() {

        String logs = """
                java.lang.NullPointerException
                    at com.bank.service.PaymentService.processPayment(PaymentService.java:87)
                    at com.bank.controller.PaymentController.pay(PaymentController.java:42)
                    at com.bank.service.TransactionService.execute(TransactionService.java:25)
                """;

        ParsedLog result = logParser.parse(logs);

        assertEquals(3, result.stackFrames().size());

        assertEquals(
                "pay",
                result.stackFrames().get(1).methodName()
        );

        assertEquals(
                25,
                result.stackFrames().get(2).lineNumber()
        );
    }

    @Test
    void shouldHandleLogsWithoutStackTrace() {

        String logs = """
                java.lang.IllegalStateException: Payment failed
                """;

        ParsedLog result = logParser.parse(logs);

        assertEquals(
                "java.lang.IllegalStateException",
                result.exceptionType()
        );

        assertTrue(result.stackFrames().isEmpty());
    }

    @Test
    void shouldHandleNormalApplicationLogs() {

        String logs = """
                INFO Application started successfully
                INFO Payment request received
                INFO Database connection established
                """;

        ParsedLog result = logParser.parse(logs);

        assertEquals("UNKNOWN", result.exceptionType());

        assertTrue(result.stackFrames().isEmpty());
    }

    @Test
    void shouldRejectEmptyLogs() {

        assertThrows(
                IllegalArgumentException.class,
                () -> logParser.parse("")
        );
    }

    @Test
    void shouldRejectNullLogs() {

        assertThrows(
                IllegalArgumentException.class,
                () -> logParser.parse(null)
        );
    }

    @Test
    void shouldHandleLogsWithTimestamps() {

        String logs = """
                2026-12-06 14:30:00 ERROR java.lang.NullPointerException: Account is null
                    at com.bank.service.AccountService.getBalance(AccountService.java:56)
                """;

        ParsedLog result = logParser.parse(logs);

        assertEquals(
                "java.lang.NullPointerException",
                result.exceptionType()
        );

        assertEquals(
                "Account is null",
                result.exceptionMessage()
        );

        assertEquals(
                56,
                result.stackFrames().get(0).lineNumber()
        );
    }

    @Test
    void shouldExtractArithmeticException() {

        String logs = """
                java.lang.ArithmeticException: / by zero
                    at com.bank.service.InterestService.calculate(InterestService.java:35)
                """;

        ParsedLog result = logParser.parse(logs);

        assertEquals(
                "java.lang.ArithmeticException",
                result.exceptionType()
        );

        assertEquals(
                "/ by zero",
                result.exceptionMessage()
        );

        assertEquals(
                "calculate",
                result.stackFrames().get(0).methodName()
        );

        assertEquals(
                35,
                result.stackFrames().get(0).lineNumber()
        );
    }
}
