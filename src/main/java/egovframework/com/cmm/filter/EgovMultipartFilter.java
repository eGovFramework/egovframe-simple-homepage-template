package egovframework.com.cmm.filter;

import java.io.IOException;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.multipart.MultipartResolver;
import org.springframework.web.multipart.support.MultipartFilter;

/**
 * multipart 파싱 필터 (Spring MultipartFilter 확장)
 *
 * multipart 요청을 파싱하다 거부되면 500(서버 오류) 대신 클라이언트 오류 상태로 응답한다.
 * <ul>
 * <li>413 Payload Too Large : 요청 전체 · 파일 1건 크기 초과 (MaxUploadSizeExceededException)</li>
 * <li>400 Bad Request : 파트 수 초과, 파트 헤더 크기 초과, 형식 오류 (MultipartException),
 *     허용되지 않은 확장자 · 파일명 오류 · 파일 개수 초과 (EgovMultipartResolver 의 SecurityException)</li>
 * </ul>
 * 거부 사유는 WARN 1줄로만 남긴다. (대량 공격 요청마다 스택트레이스를 남기지 않음)
 * 파싱에 성공한 뒤 컨트롤러 등 이후 단계에서 발생한 예외는 바꾸지 않고 그대로 전달한다.
 *
 * <pre>
 * 2026.11.30 최초 생성 (multipart 거부 응답 400/413)
 * </pre>
 */
public class EgovMultipartFilter extends MultipartFilter {

	private static final Logger LOGGER = LoggerFactory.getLogger(EgovMultipartFilter.class);

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {

		MultipartResolver multipartResolver = lookupMultipartResolver(request);

		HttpServletRequest processedRequest = request;
		if (multipartResolver.isMultipart(request)) {
			try {
				processedRequest = multipartResolver.resolveMultipart(request);
			} catch (MaxUploadSizeExceededException e) {
				reject(request, response, HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE, e);
				return;
			} catch (MultipartException | SecurityException e) {
				reject(request, response, HttpServletResponse.SC_BAD_REQUEST, e);
				return;
			}
		}

		try {
			filterChain.doFilter(processedRequest, response);
		} finally {
			if (processedRequest instanceof MultipartHttpServletRequest) {
				multipartResolver.cleanupMultipart((MultipartHttpServletRequest) processedRequest);
			}
		}
	}

	/** 거부 사유를 기록하고 오류 상태로 응답한다. (web.xml error-page 의 공통 오류 화면) */
	private void reject(HttpServletRequest request, HttpServletResponse response, int status, RuntimeException e)
			throws IOException {
		Throwable cause = e.getCause() != null ? e.getCause() : e;
		// 사유 문자열에는 클라이언트가 보낸 파일명 등이 들어갈 수 있으므로 줄바꿈을 제거한다. (로그 위조 방지)
		String reason = (cause.getClass().getSimpleName() + ": " + cause.getMessage()).replaceAll("[\\r\\n]", "_");
		LOGGER.warn("Multipart request rejected [{}] {} {} from {} : {}", status, request.getMethod(),
				request.getRequestURI().replaceAll("[\\r\\n]", "_"), request.getRemoteAddr(), reason);
		if (!response.isCommitted()) {
			response.sendError(status);
		}
	}
}
