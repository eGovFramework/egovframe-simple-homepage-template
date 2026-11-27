package egovframework.com.cmm.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.sql.Timestamp;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import egovframework.com.cmm.EgovWebUtil;
import egovframework.com.cmm.service.EgovUserDetailsService;
import egovframework.com.cmm.service.impl.EgovUserDetailsSecurityServiceImpl;
import egovframework.com.cmm.util.EgovUserDetailsHelper;
import egovframework.test.EgovTestAbstractSpringMvc;
import jakarta.annotation.Resource;

/**
 * 첨부파일 삭제 시 작성자 검증 테스트
 * <ul>
 * <li>첨부파일 삭제 URL : ROLE_ADMIN 전용 (일반 사용자는 403)</li>
 * <li>게시물 첨부파일 : 작성자 본인만 삭제 (관리자라도 작성자가 아니면 불가)</li>
 * <li>일정 첨부파일 : 등록자 본인 또는 관리자</li>
 * <li>세션이 다른 파일 토큰, 어디에도 속하지 않은 첨부파일 : 삭제 불가</li>
 * </ul>
 */
@DisplayName("첨부파일 삭제 권한")
class EgovFileDeleteAuthorizationTest extends EgovTestAbstractSpringMvc {

	private static final String DELETE_URL = "/cmm/fms/deleteFileInfs.do";
	private static final String RETURN_URL = "/cop/bbs/forUpdateBoardArticle.do";
	private static final String BBS_FILE = "FILE_TEST_BBS_000001";
	private static final String SCHDUL_FILE = "FILE_TEST_SCH_000001";
	private static final String ORPHAN_FILE = "FILE_TEST_ORP_000001";
	private static final String[] FILES = {BBS_FILE, SCHDUL_FILE, ORPHAN_FILE};

	/** 기초데이터 admin 의 고유ID (테스트 게시물 작성자) */
	private static final String ADMIN_UNIQ_ID = "USRCNFRM_00000000000";
	private static final String USER_UNIQ_ID = "USRCNFRM_00000000001";

	@Resource(name = "egov.dataSource")
	private DataSource dataSource;

	private JdbcTemplate jdbc;
	private MockHttpSession session;
	private EgovUserDetailsService testUserDetailsService;

	@BeforeEach
	void setUpData() {
		// 컨트롤러의 작성자 검증이 요청 사용자 기준으로 동작하도록 운영과 같은 구현으로 교체
		EgovUserDetailsHelper helper = new EgovUserDetailsHelper();
		testUserDetailsService = helper.getEgovUserDetailsService();
		helper.setEgovUserDetailsService(new EgovUserDetailsSecurityServiceImpl());

		jdbc = new JdbcTemplate(dataSource);
		session = new MockHttpSession();
		cleanData();

		Timestamp now = new Timestamp(System.currentTimeMillis());
		for (String file : FILES) {
			jdbc.update("INSERT INTO LETTNFILE(ATCH_FILE_ID, CREAT_DT, USE_AT) VALUES (?, ?, 'Y')", file, now);
			jdbc.update("INSERT INTO LETTNFILEDETAIL(ATCH_FILE_ID, FILE_SN, FILE_STRE_COURS, STRE_FILE_NM, ORIGNL_FILE_NM, FILE_EXTSN, FILE_CN, FILE_SIZE)"
					+ " VALUES (?, 0, '/tmp', 'TEST_FILE', 'test.txt', 'txt', '', 1)", file);
		}
		// 게시물 첨부파일 : admin 작성
		jdbc.update("INSERT INTO LETTNBBS(NTT_ID, BBS_ID, NTT_SJ, USE_AT, ATCH_FILE_ID, FRST_REGIST_PNTTM, FRST_REGISTER_ID)"
				+ " VALUES (9001, 'BBSMSTR_AAAAAAAAAAAA', '첨부파일 삭제 테스트', 'Y', ?, ?, ?)", BBS_FILE, now, ADMIN_UNIQ_ID);
		// 일정 첨부파일 : 일반 사용자 등록
		jdbc.update("INSERT INTO LETTNSCHDULINFO(SCHDUL_ID, SCHDUL_NM, ATCH_FILE_ID, FRST_REGIST_PNTTM, FRST_REGISTER_ID)"
				+ " VALUES ('SCHDUL_TEST_00000001', '첨부파일 삭제 테스트', ?, ?, ?)", SCHDUL_FILE, now, USER_UNIQ_ID);
	}

	@AfterEach
	void tearDownData() {
		cleanData();
		new EgovUserDetailsHelper().setEgovUserDetailsService(testUserDetailsService);
	}

	private void cleanData() {
		jdbc.update("DELETE FROM LETTNBBS WHERE NTT_ID = 9001");
		jdbc.update("DELETE FROM LETTNSCHDULINFO WHERE SCHDUL_ID = 'SCHDUL_TEST_00000001'");
		for (String file : FILES) {
			jdbc.update("DELETE FROM LETTNFILEDETAIL WHERE ATCH_FILE_ID = ?", file);
			jdbc.update("DELETE FROM LETTNFILE WHERE ATCH_FILE_ID = ?", file);
		}
	}

	/** 화면(EgovFileList)과 동일하게 "세션지문|atchFileId" 를 암호화한 삭제 토큰 */
	private String token(MockHttpSession tokenSession, String atchFileId) {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setSession(tokenSession);
		return EgovFileMngController.encrypt(EgovWebUtil.sessionFingerprint(request) + "|" + atchFileId);
	}

	private void deleteAs(RequestPostProcessor user, String token, ResultMatcher expected) throws Exception {
		mockMvc.perform(post(DELETE_URL).session(session).with(user).with(csrf())
				.param("atchFileId", token).param("fileSn", "0").param("returnUrl", RETURN_URL))
				.andExpect(result -> assertEquals(null, result.getResolvedException(), "처리 중 예외"))
				.andExpect(expected);
	}

	private int fileCount(String atchFileId) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM LETTNFILEDETAIL WHERE ATCH_FILE_ID = ?", Integer.class, atchFileId);
	}

	private static ResultMatcher accessDenied() {
		return result -> {
			assertNotNull(result.getModelAndView(), "ModelAndView");
			assertEquals("cmm/error/accessDenied", result.getModelAndView().getViewName());
		};
	}

	@Test
	@DisplayName("일반 사용자는 첨부파일 삭제 URL 에 접근할 수 없다 (ROLE_ADMIN 전용)")
	void bbsFileByUser() throws Exception {
		deleteAs(loginUserAs("user1", USER_UNIQ_ID, "ROLE_USER"), token(session, BBS_FILE), forbidden());
		assertEquals(1, fileCount(BBS_FILE));
	}

	@Test
	@DisplayName("게시물 작성자가 아니면 관리자라도 첨부파일을 삭제할 수 없다")
	void bbsFileByOtherAdmin() throws Exception {
		deleteAs(loginUserAs("admin2", "USRCNFRM_00000000002", "ROLE_USER", "ROLE_ADMIN"), token(session, BBS_FILE), accessDenied());
		assertEquals(1, fileCount(BBS_FILE));
	}

	@Test
	@DisplayName("게시물 작성자 본인은 첨부파일을 삭제할 수 있다")
	void bbsFileByOwner() throws Exception {
		deleteAs(admin(), token(session, BBS_FILE), redirectedUrl(RETURN_URL));
		assertEquals(0, fileCount(BBS_FILE));
	}

	@Test
	@DisplayName("다른 세션에서 발급된 파일 토큰으로는 삭제할 수 없다")
	void otherSessionToken() throws Exception {
		deleteAs(admin(), token(new MockHttpSession(), BBS_FILE), accessDenied());
		assertEquals(1, fileCount(BBS_FILE));
	}

	@Test
	@DisplayName("게시물/일정에 속하지 않은 첨부파일은 삭제할 수 없다")
	void orphanFile() throws Exception {
		deleteAs(admin(), token(session, ORPHAN_FILE), accessDenied());
		assertEquals(1, fileCount(ORPHAN_FILE));
	}

	@Test
	@DisplayName("일정 첨부파일은 관리자가 삭제할 수 있다 (일정 수정 권한과 동일)")
	void schdulFileByAdmin() throws Exception {
		deleteAs(admin(), token(session, SCHDUL_FILE), redirectedUrl(RETURN_URL));
		assertEquals(0, fileCount(SCHDUL_FILE));
	}
}
