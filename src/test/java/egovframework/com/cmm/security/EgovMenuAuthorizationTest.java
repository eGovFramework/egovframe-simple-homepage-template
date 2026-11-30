package egovframework.com.cmm.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import egovframework.com.cmm.service.EgovUserDetailsService;
import egovframework.com.cmm.service.impl.EgovUserDetailsSecurityServiceImpl;
import egovframework.com.cmm.util.EgovUserDetailsHelper;
import egovframework.test.EgovTestAbstractSpringMvc;

/**
 * 메뉴별 접근권한 및 게시물 수정/삭제/답변 권한 테스트
 * <p>
 * URL 권한은 DB(LETTNROLEINFO, LETTNAUTHORROLERELATE)의 정규식 규칙으로 판단하며, 정규식은 "경로?쿼리스트링" 과
 * 일치하므로 menuNo, linkIndex 처럼 규칙에 쓰이는 파라미터는 queryParam 으로 전달한다.
 * </p>
 * <ul>
 * <li>[사이트관리] : ROLE_ADMIN</li>
 * <li>[알림마당] : 목록/상세 조회는 ROLE_USER, 게시물 등록/수정/삭제는 ROLE_ADMIN</li>
 * <li>[사이트소개], [정보마당], [고객지원] : 제한 없음 (단, [묻고답하기]는 로그인 사용자)</li>
 * <li>게시물 수정/삭제 : 작성자 본인(ROLE_ADMIN), 답변 : ROLE_ADMIN</li>
 * </ul>
 */
@DisplayName("메뉴별 접근권한")
class EgovMenuAuthorizationTest extends EgovTestAbstractSpringMvc {

	private static final String LOGIN_PAGE = "**/uat/uia/egovLoginUsr.do";
	private static final String NOTICE_BBS_ID = "BBSMSTR_AAAAAAAAAAAA";
	/** 기초데이터 게시물(nttId=1)의 작성자는 admin(USRCNFRM_00000000000) */
	private static final String NOTICE_NTT_ID = "1";

	/** 일반 사용자 (ROLE_USER) */
	private static RequestPostProcessor user() {
		return loginUserAs("user1", "USRCNFRM_00000000001", "ROLE_USER");
	}

	/** 게시물 작성자가 아닌 관리자 */
	private static RequestPostProcessor otherAdmin() {
		return loginUserAs("admin2", "USRCNFRM_00000000002", "ROLE_USER", "ROLE_ADMIN");
	}

	private EgovUserDetailsService testUserDetailsService;

	/**
	 * 테스트 공통 컨텍스트는 EgovUserDetailsHelper 가 항상 더미 관리자를 반환하도록 설정되어 있으므로,
	 * 컨트롤러의 작성자/관리자 검증이 요청 사용자 기준으로 동작하도록 운영과 같은 Spring Security 기반 구현으로 교체한다.
	 */
	@BeforeEach
	void useSecurityUserDetailsService() {
		EgovUserDetailsHelper helper = new EgovUserDetailsHelper();
		testUserDetailsService = helper.getEgovUserDetailsService();
		helper.setEgovUserDetailsService(new EgovUserDetailsSecurityServiceImpl());
	}

	@AfterEach
	void restoreUserDetailsService() {
		new EgovUserDetailsHelper().setEgovUserDetailsService(testUserDetailsService);
	}

	/** 컨트롤러가 반환한 뷰 이름 검증 */
	private static ResultMatcher viewName(String expected) {
		return result -> {
			assertNotNull(result.getModelAndView(), "ModelAndView");
			assertEquals(expected, result.getModelAndView().getViewName());
		};
	}

	// ----- 1. [사이트관리] : ROLE_ADMIN -----

	@Test
	@DisplayName("[사이트관리] 일정관리는 비로그인 시 로그인 화면으로, 일반 사용자는 거부된다")
	void siteManageSchedule() throws Exception {
		mockMvc.perform(get("/cop/smt/sim/EgovIndvdlSchdulManageMonthList.do"))
				.andExpect(redirectedUrlPattern(LOGIN_PAGE));
		mockMvc.perform(get("/cop/smt/sim/EgovIndvdlSchdulManageMonthList.do").with(user()))
				.andExpect(forbidden());
		mockMvc.perform(post("/cop/smt/sim/EgovIndvdlSchdulManageRegist.do").with(csrf()).with(user()))
				.andExpect(forbidden());
		mockMvc.perform(post("/cop/smt/sim/EgovIndvdlSchdulManageModifyActor.do").with(user()).with(csrf()))
				.andExpect(forbidden());
	}

	@Test
	@DisplayName("[사이트관리] 일정 삭제(cmd=del)는 일반 사용자에게 거부된다 (상세 URL 은 ROLE_USER 허용, 삭제는 컨트롤러에서 관리자 확인)")
	void siteManageScheduleDelete() throws Exception {
		mockMvc.perform(post("/cop/smt/sim/EgovIndvdlSchdulManageDetail.do").param("cmd", "del").with(user()).with(csrf()))
				.andExpect(viewName("cmm/error/accessDenied"));
	}

	@Test
	@DisplayName("[사이트관리] 게시판템플릿/생성/사용관리는 일반 사용자에게 거부된다")
	void siteManageBoardAdmin() throws Exception {
		mockMvc.perform(get("/cop/com/selectTemplateInfs.do").with(user())).andExpect(forbidden());
		mockMvc.perform(get("/cop/bbs/SelectBBSMasterInfs.do").with(user())).andExpect(forbidden());
		mockMvc.perform(get("/cop/com/selectBBSUseInfs.do").with(user())).andExpect(forbidden());
	}

	@Test
	@DisplayName("[사이트관리] 공지사항관리(menuNo=55)는 일반 사용자에게 거부된다")
	void siteManageNoticeMenu() throws Exception {
		mockMvc.perform(get("/cop/bbs/selectBoardList.do").param("bbsId", NOTICE_BBS_ID).queryParam("menuNo", "55").with(user()))
				.andExpect(forbidden());
	}

	@Test
	@DisplayName("[사이트관리] 관리자는 공지사항관리(menuNo=55)에 접근할 수 있다")
	void siteManageNoticeMenuAdmin() throws Exception {
		mockMvc.perform(get("/cop/bbs/selectBoardList.do").param("bbsId", NOTICE_BBS_ID).queryParam("menuNo", "55").with(admin()))
				.andExpect(viewName("cop/bbs/EgovNoticeList"));
	}

	// ----- 2. [알림마당] : ROLE_USER -----

	@Test
	@DisplayName("[알림마당] 비로그인 사용자는 로그인 화면으로 이동한다")
	void noticeMenuAnonymous() throws Exception {
		mockMvc.perform(get("/cop/smt/sim/EgovIndvdlSchdulManageWeekList.do"))
				.andExpect(redirectedUrlPattern(LOGIN_PAGE));
		mockMvc.perform(get("/cop/smt/sim/EgovIndvdlSchdulManageDailyList.do"))
				.andExpect(redirectedUrlPattern(LOGIN_PAGE));
		mockMvc.perform(get("/cop/bbs/selectBoardList.do").param("bbsId", NOTICE_BBS_ID).param("menuNo", "43"))
				.andExpect(redirectedUrlPattern(LOGIN_PAGE));
		mockMvc.perform(post("/cop/bbs/selectBoardArticle.do").with(csrf()).param("bbsId", NOTICE_BBS_ID).param("nttId", NOTICE_NTT_ID))
				.andExpect(redirectedUrlPattern(LOGIN_PAGE));
	}

	@Test
	@DisplayName("[알림마당] 일반 사용자는 공지사항 목록·상세를 조회할 수 있다")
	void noticeMenuUser() throws Exception {
		mockMvc.perform(get("/cop/bbs/selectBoardList.do").param("bbsId", NOTICE_BBS_ID).param("menuNo", "43").with(user()))
				.andExpect(viewName("cop/bbs/EgovNoticeList"));
		mockMvc.perform(post("/cop/bbs/selectBoardArticle.do").with(csrf()).param("bbsId", NOTICE_BBS_ID).param("nttId", NOTICE_NTT_ID).with(user()))
				.andExpect(viewName("cop/bbs/EgovNoticeInqire"));
		mockMvc.perform(get("/cop/smt/sim/EgovIndvdlSchdulManageWeekList.do").with(user()))
				.andExpect(status().isOk());
	}

	@Test
	@DisplayName("[알림마당] 일반 사용자는 게시물 등록/수정/삭제 및 첨부파일 수정/삭제를 할 수 없다")
	void noticeMenuUserWriteDenied() throws Exception {
		mockMvc.perform(post("/cop/bbs/addBoardArticle.do").with(csrf()).param("bbsId", NOTICE_BBS_ID).param("menuNo", "43").with(user()))
				.andExpect(forbidden());
		mockMvc.perform(post("/cop/bbs/insertBoardArticle.do").param("bbsId", NOTICE_BBS_ID).with(user()).with(csrf()))
				.andExpect(forbidden());
		mockMvc.perform(post("/cop/bbs/forUpdateBoardArticle.do").with(csrf()).param("bbsId", NOTICE_BBS_ID).param("nttId", NOTICE_NTT_ID).with(user()))
				.andExpect(forbidden());
		mockMvc.perform(post("/cop/bbs/updateBoardArticle.do").param("bbsId", NOTICE_BBS_ID).param("nttId", NOTICE_NTT_ID).with(user()).with(csrf()))
				.andExpect(forbidden());
		mockMvc.perform(post("/cop/bbs/deleteBoardArticle.do").param("bbsId", NOTICE_BBS_ID).param("nttId", NOTICE_NTT_ID).with(user()).with(csrf()))
				.andExpect(forbidden());
		mockMvc.perform(post("/cmm/fms/selectFileInfsForUpdate.do").with(csrf()).with(user()))
				.andExpect(forbidden());
		mockMvc.perform(post("/cmm/fms/deleteFileInfs.do").with(user()).with(csrf()))
				.andExpect(forbidden());
	}

	@Test
	@DisplayName("관리자는 게시물 등록 화면에 접근할 수 있다")
	void noticeMenuAdminWrite() throws Exception {
		mockMvc.perform(post("/cop/bbs/addBoardArticle.do").with(csrf()).param("bbsId", NOTICE_BBS_ID).param("menuNo", "43").with(admin()))
				.andExpect(viewName("cop/bbs/EgovNoticeRegist"));
	}

	// ----- 3. [사이트소개], [정보마당], [고객지원] : 제한 없음 -----

	@Test
	@DisplayName("[사이트소개]·[정보마당]·[고객지원] 화면은 비로그인 사용자도 접근할 수 있다")
	void publicMenus() throws Exception {
		for (String linkIndex : new String[] {"9", "10", "11", "12", "13", "14", "15", "17"}) {
			mockMvc.perform(get("/EgovPageLink.do").queryParam("linkIndex", linkIndex))
					.andExpect(status().isOk());
		}
	}

	// ----- 4. [고객지원 > 묻고답하기] : 로그인 사용자 -----

	@Test
	@DisplayName("[묻고답하기] 비로그인 사용자는 로그인 화면으로 이동한다")
	void qnaAnonymous() throws Exception {
		mockMvc.perform(get("/EgovPageLink.do").queryParam("menuNo", "32").queryParam("linkIndex", "16"))
				.andExpect(redirectedUrlPattern(LOGIN_PAGE));
		mockMvc.perform(get("/EgovPageLink.do").queryParam("linkIndex", "7"))
				.andExpect(redirectedUrlPattern(LOGIN_PAGE));
	}

	@Test
	@DisplayName("[묻고답하기] 로그인 사용자는 관리자/사용자 상관없이 접근할 수 있다")
	void qnaLoggedIn() throws Exception {
		mockMvc.perform(get("/EgovPageLink.do").queryParam("menuNo", "32").queryParam("linkIndex", "16").with(user()))
				.andExpect(viewName("main/sample_menu/EgovQA"));
		mockMvc.perform(get("/EgovPageLink.do").queryParam("linkIndex", "7").with(admin()))
				.andExpect(viewName("main/sample_menu/EgovQADetail"));
	}

	// ----- 5. 게시물 수정/삭제 : 작성자 본인 -----

	@Test
	@DisplayName("작성자가 아닌 사용자는 관리자라도 게시물 수정 화면에 접근할 수 없다")
	void updateByNonOwner() throws Exception {
		mockMvc.perform(post("/cop/bbs/forUpdateBoardArticle.do").with(csrf()).param("bbsId", NOTICE_BBS_ID).param("nttId", NOTICE_NTT_ID).with(otherAdmin()))
				.andExpect(viewName("cmm/error/accessDenied"));
	}

	@Test
	@DisplayName("작성자 본인은 게시물 수정 화면에 접근할 수 있다")
	void updateByOwner() throws Exception {
		mockMvc.perform(post("/cop/bbs/forUpdateBoardArticle.do").with(csrf()).param("bbsId", NOTICE_BBS_ID).param("nttId", NOTICE_NTT_ID).with(admin()))
				.andExpect(viewName("cop/bbs/EgovNoticeUpdt"));
	}

	@Test
	@DisplayName("작성자가 아닌 사용자는 관리자라도 게시물을 삭제할 수 없다")
	void deleteByNonOwner() throws Exception {
		mockMvc.perform(post("/cop/bbs/deleteBoardArticle.do").param("bbsId", NOTICE_BBS_ID).param("nttId", NOTICE_NTT_ID).with(otherAdmin()).with(csrf()))
				.andExpect(viewName("cmm/error/accessDenied"));
	}

	// ----- 6. 답변 : ROLE_ADMIN -----

	@Test
	@DisplayName("일반 사용자는 답변 화면/등록에 접근할 수 없다")
	void replyByUser() throws Exception {
		mockMvc.perform(post("/cop/bbs/addReplyBoardArticle.do").with(csrf()).param("bbsId", NOTICE_BBS_ID).param("nttId", NOTICE_NTT_ID).with(user()))
				.andExpect(forbidden());
		mockMvc.perform(post("/cop/bbs/replyBoardArticle.do").param("bbsId", NOTICE_BBS_ID).param("nttId", NOTICE_NTT_ID).with(user()).with(csrf()))
				.andExpect(forbidden());
	}

	@Test
	@DisplayName("관리자는 답변 화면에 접근할 수 있다")
	void replyByAdmin() throws Exception {
		mockMvc.perform(post("/cop/bbs/addReplyBoardArticle.do").with(csrf()).param("bbsId", NOTICE_BBS_ID).param("nttId", NOTICE_NTT_ID).with(admin()))
				.andExpect(viewName("cop/bbs/EgovNoticeReply"));
	}
}
