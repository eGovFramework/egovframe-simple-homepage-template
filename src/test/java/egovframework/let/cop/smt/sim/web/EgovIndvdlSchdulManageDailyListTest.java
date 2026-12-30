package egovframework.let.cop.smt.sim.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

import egovframework.test.EgovTestAbstractSpringMvc;

class EgovIndvdlSchdulManageDailyListTest extends EgovTestAbstractSpringMvc {

	private Map<String, Object> daily(int year, int month, int day) throws Exception {
		return mockMvc.perform(get("/cop/smt/sim/EgovIndvdlSchdulManageDailyList.do")
				.with(loginUser("user1", "ROLE_USER"))
				.param("year", Integer.toString(year)).param("month", Integer.toString(month - 1))
				.param("day", Integer.toString(day))).andExpect(status().isOk())
				.andReturn().getModelAndView().getModel();
	}

	@Test
	void staysWithinSelectedMonth() throws Exception {
		assertEquals(1, daily(2026, 12, 0).get("day"));
		assertEquals(30, daily(2026, 4, 31).get("day"));
		assertEquals(28, daily(2029, 2, 29).get("day"));
	}

	@Test
	@Transactional
	@Sql(statements = """
			INSERT INTO LETTNSCHDULINFO (SCHDUL_ID, SCHDUL_KND_CODE, SCHDUL_NM, SCHDUL_BEGINDE, SCHDUL_ENDDE)
			VALUES ('TEST_LEAP_DAY', '2', '윤일 행사', TIMESTAMP '2028-02-29 09:00:00', TIMESTAMP '2028-02-29 10:00:00');
			""")
	void showsLeapDayEventsWhenMovingFromJanuary31() throws Exception {
		Map<String, Object> model = daily(2028, 2, 31);
		assertEquals(29, model.get("day"));
		List<?> events = (List<?>) model.get("resultList");
		assertTrue(events.stream().anyMatch(event -> "윤일 행사".equals(((Map<?, ?>) event).get("schdulNm"))));
	}
}
