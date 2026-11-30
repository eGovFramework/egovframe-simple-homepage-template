package egovframework.com.cmm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import javax.validation.ConstraintViolation;
import javax.validation.Validation;
import javax.validation.Validator;
import javax.validation.constraints.Pattern;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.validation.ValidatorFactory;

import egovframework.let.cop.bbs.service.Board;
import egovframework.let.cop.bbs.service.BoardMaster;
import egovframework.let.cop.com.service.BoardUseInf;
import egovframework.let.cop.com.service.TemplateInf;
import egovframework.let.cop.smt.sim.service.IndvdlSchdulManageVO;

/**
 * 화면 검증(EgovValidation.js)과 서버 Bean Validation 규칙 일치 테스트
 * - 공백 문자만 입력한 필수값 (EgovValidationPattern.NOT_ONLY_WHITESPACE)
 * - 공지 제목 길이(5~200), 첨부가능파일 숫자(0 이상)
 */
class EgovValidationPatternTest {

	/** 화면 required 규칙(JavaScript String.trim)이 빈 값으로 보는 공백 문자 입력 */
	private static final String[] BLANKS = { " ", "   ", "\t", "\r\n", "　", " ", "﻿", " \t　\n" };

	/** 공백 외 문자가 있어 통과해야 하는 값 */
	private static final String[] NOT_BLANKS = { "a", " a ", "가 나", "　값　", "줄\n바꿈" };

	/** @EgovNullCheck 가 붙은 필수 필드 (VO 별) */
	private static final Object[][] REQUIRED_FIELDS = {
			{ Board.class, new String[] { "ntceBgnde", "ntceEndde", "ntcrNm", "nttCn", "nttSj", "password" } },
			{ BoardMaster.class, new String[] { "bbsAttrbCode", "bbsIntrcn", "bbsNm", "bbsTyCode", "fileAtchPosblAt",
					"replyPosblAt", "tmplatNm" } },
			{ TemplateInf.class, new String[] { "tmplatCours", "tmplatNm", "tmplatSeCode" } },
			{ BoardUseInf.class, new String[] { "bbsNm", "trgetNm" } },
			{ IndvdlSchdulManageVO.class, new String[] { "schdulSe", "schdulNm", "schdulCn", "schdulIpcrCode",
					"schdulBgndeHH", "schdulBgndeMM", "schdulEnddeHH", "schdulEnddeMM", "schdulBgndeYYYMMDD",
					"schdulEnddeYYYMMDD", "schdulDeptName", "schdulChargerName" } }, };

	private static ValidatorFactory factory;
	private static Validator validator;

	@BeforeAll
	static void setUp() {
		factory = Validation.buildDefaultValidatorFactory();
		validator = factory.getValidator();
	}

	@AfterAll
	static void tearDown() {
		factory.close();
	}

	private static <T> long patternViolations(Class<T> type, String property, Object value) {
		Set<ConstraintViolation<T>> violations = validator.validateValue(type, property, value);
		return violations.stream()
				.filter(v -> v.getConstraintDescriptor().getAnnotation().annotationType() == Pattern.class).count();
	}

	@Test
	void 공백만입력한_필수값은_Pattern_위반() {
		for (Object[] row : REQUIRED_FIELDS) {
			Class<?> type = (Class<?>) row[0];
			for (String field : (String[]) row[1]) {
				for (String blank : BLANKS) {
					assertEquals(1, patternViolations(type, field, blank),
							type.getSimpleName() + "." + field + " 공백 입력 [" + blank.replace("\n", "\\n") + "]");
				}
			}
		}
	}

	@Test
	void 공백외_문자가_있거나_빈값이면_Pattern_통과() {
		for (Object[] row : REQUIRED_FIELDS) {
			Class<?> type = (Class<?>) row[0];
			for (String field : (String[]) row[1]) {
				for (String value : NOT_BLANKS) {
					assertEquals(0, patternViolations(type, field, value), type.getSimpleName() + "." + field + "=" + value);
				}
				// 빈 값 · null 은 @EgovNullCheck 가 처리 (오류 중복 방지)
				assertEquals(0, patternViolations(type, field, ""), type.getSimpleName() + "." + field + " 빈 값");
				assertEquals(0, patternViolations(type, field, null), type.getSimpleName() + "." + field + " null");
			}
		}
	}

	@Test
	void 공지제목은_5자이상_200자이하() {
		assertTrue(!validator.validateValue(Board.class, "nttSj", "abcd").isEmpty(), "4자는 오류");
		assertTrue(validator.validateValue(Board.class, "nttSj", "abcde").isEmpty(), "5자는 통과");
		assertTrue(validator.validateValue(Board.class, "nttSj", repeat('x', 200)).isEmpty(), "200자는 통과");
		assertTrue(!validator.validateValue(Board.class, "nttSj", repeat('x', 201)).isEmpty(), "201자는 오류");
	}

	@Test
	void 첨부가능파일숫자는_0이상() {
		assertTrue(!validator.validateValue(BoardMaster.class, "posblAtchFileNumber", -1).isEmpty(), "-1 은 오류");
		assertTrue(validator.validateValue(BoardMaster.class, "posblAtchFileNumber", 0).isEmpty(), "0 은 통과");
		assertTrue(validator.validateValue(BoardMaster.class, "posblAtchFileNumber", 3).isEmpty(), "3 은 통과");
	}

	private static String repeat(char c, int count) {
		StringBuilder sb = new StringBuilder(count);
		for (int i = 0; i < count; i++) {
			sb.append(c);
		}
		return sb.toString();
	}

}
