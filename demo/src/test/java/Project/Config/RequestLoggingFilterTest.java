package Project.Config;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RequestLoggingFilterTest {

    private RequestLoggingFilter filter;
    private Logger logger;
    private ListAppender<ILoggingEvent> listAppender;

    @BeforeEach
    void setUp() {
        filter = new RequestLoggingFilter();
        logger = (Logger) LoggerFactory.getLogger(RequestLoggingFilter.class);
        listAppender = new ListAppender<>();
        listAppender.start();
        logger.addAppender(listAppender);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(listAppender);
    }

    @Test
    void shouldNotFilter_shouldSkipActuatorEndpoints() {
        assertTrue(filter.shouldNotFilter(new MockHttpServletRequest("GET", "/actuator/health")));
        assertTrue(filter.shouldNotFilter(new MockHttpServletRequest("GET", "/actuator/prometheus")));
        assertFalse(filter.shouldNotFilter(new MockHttpServletRequest("GET", "/api/v1/products")));
    }

    @Test
    void doFilterInternal_shouldLogInfoFor2xxResponse() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/products");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(200);
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertEquals(1, listAppender.list.size());
        ILoggingEvent event = listAppender.list.get(0);
        assertEquals(Level.INFO, event.getLevel());
        assertTrue(event.getFormattedMessage().contains("[HTTP] GET /api/v1/products -> 200"));
    }

    @Test
    void doFilterInternal_shouldLogWarnFor4xxAndErrorFor5xx() throws ServletException, IOException {
        MockHttpServletRequest req404 = new MockHttpServletRequest("GET", "/api/v1/products/999");
        MockHttpServletResponse res404 = new MockHttpServletResponse();
        res404.setStatus(404);
        filter.doFilter(req404, res404, mock(FilterChain.class));

        MockHttpServletRequest req500 = new MockHttpServletRequest("POST", "/api/v1/orders");
        MockHttpServletResponse res500 = new MockHttpServletResponse();
        res500.setStatus(500);
        filter.doFilter(req500, res500, mock(FilterChain.class));

        assertEquals(2, listAppender.list.size());
        assertEquals(Level.WARN, listAppender.list.get(0).getLevel());
        assertEquals(Level.ERROR, listAppender.list.get(1).getLevel());
    }
}
