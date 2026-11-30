package egovframework.com.cmm.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import egovframework.test.EgovTestAbstractSpringMvc;

/**
 * 요청 방식 테스트 : 메뉴 화면은 GET/POST 모두 허용하고, 그 외 화면은 POST 만 허용한다.
 * (메뉴 URL 은 DB URL 권한 규칙이 쿼리스트링의 menuNo, linkIndex 를 사용하므로 GET 을 유지한다)
 */
@DisplayName("요청 방식(GET/POST)")
class EgovRequestMethodTest extends EgovTestAbstractSpringMvc {

	private static final String NOTICE_BBS_ID = "BBSMSTR_AAAAAAAAAAAA";

	@Test
	@DisplayName("메뉴 화면은 GET 으로 접근할 수 있다")
	void menuAllowsGet() throws Exception {
		mockMvc.perform(get("/cmm/main/mainPage.do")).andExpect(status().isOk());
		mockMvc.perform(get("/EgovPageLink.do").queryParam("menuNo", "11").queryParam("linkIndex", "9")).andExpect(status().isOk());
		mockMvc.perform(get("/cop/bbs/selectBoardList.do").param("bbsId", NOTICE_BBS_ID).queryParam("menuNo", "43").with(admin()))
				.andExpect(status().isOk());
		mockMvc.perform(get("/cop/smt/sim/EgovIndvdlSchdulManageWeekList.do").queryParam("menuNo", "42").with(admin()))
				.andExpect(status().isOk());
	}

	@Test
	@DisplayName("메뉴 화면의 검색/페이징은 POST 로도 접근할 수 있다")
	void menuAllowsPost() throws Exception {
		mockMvc.perform(post("/cop/bbs/selectBoardList.do").param("bbsId", NOTICE_BBS_ID).param("pageIndex", "1").with(admin()).with(csrf()))
				.andExpect(status().isOk());
	}

	@Test
	@DisplayName("메뉴가 아닌 화면은 GET 으로 접근할 수 없다 (405)")
	void nonMenuRejectsGet() throws Exception {
		mockMvc.perform(get("/cop/bbs/selectBoardArticle.do").param("bbsId", NOTICE_BBS_ID).param("nttId", "1").with(admin()))
				.andExpect(status().isMethodNotAllowed());
		mockMvc.perform(get("/cop/bbs/forUpdateBoardArticle.do").param("bbsId", NOTICE_BBS_ID).param("nttId", "1").with(admin()))
				.andExpect(status().isMethodNotAllowed());
		mockMvc.perform(get("/cop/smt/sim/EgovIndvdlSchdulManageDetail.do").param("schdulId", "1").with(admin()))
				.andExpect(status().isMethodNotAllowed());
		mockMvc.perform(get("/cop/com/selectTemplateInf.do").param("tmplatId", "1").with(admin()))
				.andExpect(status().isMethodNotAllowed());
		mockMvc.perform(get("/cmm/fms/FileDown.do").with(admin()))
				.andExpect(status().isMethodNotAllowed());
	}

	@Test
	@DisplayName("메뉴가 아닌 화면은 POST 로 접근할 수 있다")
	void nonMenuAllowsPost() throws Exception {
		mockMvc.perform(post("/cop/bbs/selectBoardArticle.do").param("bbsId", NOTICE_BBS_ID).param("nttId", "1").with(admin()).with(csrf()))
				.andExpect(status().isOk());
	}
}
