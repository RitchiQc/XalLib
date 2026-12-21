package org.xaltar.xallib.log;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class XalLogTest {
    @Test
    void dispatchesRecordsToSinksAndFiltersByLevel() throws Exception {
        List<LogRecord> records = new ArrayList<>();
        XalLog.setMinLevel(LogLevel.INFO);
        AutoCloseable sink = XalLog.addSink(records::add);
        try {
            XalLog log = XalLog.forTag("test");
            log.trace("hidden");
            log.debug("hidden");
            log.info("hello");
            log.warn("careful", new IllegalStateException("oops"));
            assertEquals(2, records.size());
            LogRecord info = records.get(0);
            assertEquals(LogLevel.INFO, info.level());
            assertEquals("test", info.tag());
            assertEquals("hello", info.message());
            assertTrue(info.format().contains("[INFO] [test] hello"));
            LogRecord warn = records.get(1);
            assertEquals(LogLevel.WARN, warn.level());
            assertNotNull(warn.error());
            assertTrue(warn.format().contains("IllegalStateException: oops"));
            XalLog.setMinLevel(LogLevel.TRACE);
            log.trace("now visible");
            assertEquals(3, records.size());
        } finally {
            sink.close();
            XalLog.setMinLevel(LogLevel.INFO);
        }
    }

    @Test
    void closingSinkStopsDelivery() throws Exception {
        List<LogRecord> records = new ArrayList<>();
        AutoCloseable sink = XalLog.addSink(records::add);
        try {
            XalLog.forTag("t").info("one");
            sink.close();
            XalLog.forTag("t").info("two");
            assertEquals(1, records.size());
        } finally {
            sink.close();
        }
    }

    @Test
    void faultySinkDoesNotBreakOthers() throws Exception {
        List<LogRecord> records = new ArrayList<>();
        AutoCloseable bad = XalLog.addSink(record -> {
            throw new IllegalStateException("sink");
        });
        AutoCloseable good = XalLog.addSink(records::add);
        try {
            XalLog.forTag("t").error("kept");
            assertEquals(1, records.size());
        } finally {
            bad.close();
            good.close();
        }
    }
}
