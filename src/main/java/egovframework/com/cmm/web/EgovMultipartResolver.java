package egovframework.com.cmm.web;

/*
 * Copyright 2001-2006 The Apache Software Foundation.
 *
 * Licensed under the Apache License, Version 2.0 (the ";License&quot;);
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS"; BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
import java.util.List;
import java.util.Map;

import javax.servlet.ServletContext;
import javax.servlet.http.HttpServletRequest;

import org.apache.commons.fileupload.FileItem;
import org.apache.commons.fileupload.FileItemFactory;
import org.apache.commons.fileupload.FileUpload;
import org.apache.commons.fileupload.FileUploadBase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.multipart.commons.CommonsMultipartResolver;

import egovframework.com.cmm.service.EgovProperties;
import egovframework.let.utl.fcc.service.EgovFileUploadUtil;

/**
 * 실행환경의 파일업로드 처리를 위한 기능 클래스 (Commons FileUpload 기반)
 *
 * <pre>
 * 2009.03.25 이삼섭   최초 생성
 * 2025.07.01 유지보수 파일 확장자·크기·개수 검증 추가
 * 2026.11.08 유지보수 실행환경 4.3.2(Spring Framework 5.3, CommonsMultipartResolver) 기반으로 변경
 * 2026.11.30 유지보수 파싱 단계 파트 수 제한(fileCountMax) 추가 (CVE-2023-24998)
 * </pre>
 *
 * @author 공통서비스개발팀 이삼섭
 * @since 2009.06.01
 */
public class EgovMultipartResolver extends CommonsMultipartResolver {

	private static final Logger LOGGER = LoggerFactory.getLogger(EgovMultipartResolver.class);

	public EgovMultipartResolver() {
		super();
	}

	/**
	 * 첨부파일 처리를 위한 multipart resolver를 생성한다.
	 *
	 * @param servletContext
	 */
	public EgovMultipartResolver(ServletContext servletContext) {
		super(servletContext);
	}

	/** 파트 수 설정이 없거나 잘못된 경우의 기본값 */
	private static final int DEFAULT_MAX_PART_COUNT = 100;

	/**
	 * Commons FileUpload 파서를 생성하면서 요청 1건의 최대 파트 수(일반 필드 + 파일)를 제한한다.
	 * 제한을 넘으면 파싱 도중 FileCountLimitExceededException 이 발생해 MultipartException 으로 거부되므로,
	 * 파싱이 끝난 뒤 수행하는 validateFileCount 와 달리 대량 파트 요청의 메모리 · 임시파일 소모를 막는다. (CVE-2023-24998)
	 * 이 메소드는 상위 클래스 생성자와 prepareFileUpload(인코딩 변경 시)에서 모두 호출되므로 정적 설정만 사용한다.
	 * (파트 헤더 크기는 commons-fileupload 1.6.0 기본값 512 byte 로 제한된다 : CVE-2025-48976)
	 */
	@Override
	protected FileUpload newFileUpload(FileItemFactory fileItemFactory) {
		FileUpload fileUpload = super.newFileUpload(fileItemFactory);
		fileUpload.setFileCountMax(getMaxPartCount());
		return fileUpload;
	}

	/**
	 * 최대 파트 수를 반환한다. (Globals.fileUpload.maxPartCount, 1 이상)
	 *
	 * @return 최대 파트 수
	 */
	private static int getMaxPartCount() {
		String maxPartCountStr = EgovProperties.getProperty("Globals.fileUpload.maxPartCount");
		if (StringUtils.hasText(maxPartCountStr)) {
			try {
				int maxPartCount = Integer.parseInt(maxPartCountStr.trim());
				if (maxPartCount > 0) {
					return maxPartCount;
				}
			} catch (NumberFormatException e) {
				// 아래에서 기본값 사용
			}
			LOGGER.warn("Invalid maxPartCount configuration: {}, using default {}", maxPartCountStr, DEFAULT_MAX_PART_COUNT);
		}
		return DEFAULT_MAX_PART_COUNT;
	}

	/**
	 * multipart 요청을 파싱하여 파일 업로드 보안 검증을 수행한다.
	 *
	 * @param request HTTP 요청
	 * @return MultipartHttpServletRequest
	 * @throws MultipartException multipart 파싱 중 오류 발생 시
	 */
	@Override
	public MultipartHttpServletRequest resolveMultipart(HttpServletRequest request) throws MultipartException {
		// 거부 사유 로그(WARN, 1줄)와 HTTP 상태 응답(400/413)은 EgovMultipartFilter 가 담당한다.
		// (대량 공격 요청마다 스택트레이스를 남기지 않도록 여기서는 로그를 남기지 않는다)
		return super.resolveMultipart(request);
	}

	/**
	 * 파싱 오류의 원인을 정확히 구분한다.
	 * Spring 은 파트 헤더 크기 초과(commons-fileupload partHeaderSizeMax)도 SizeLimitExceededException 이라는 이유로
	 * MaxUploadSizeExceededException(요청 크기 초과)으로 바꾸므로, 이 경우는 잘못된 요청(400)으로 다시 분류한다.
	 */
	@Override
	protected MultipartParsingResult parseRequest(HttpServletRequest request) throws MultipartException {
		try {
			return super.parseRequest(request);
		} catch (MaxUploadSizeExceededException e) {
			if (e.getCause() instanceof FileUploadBase.SizeLimitExceededException
					&& ((FileUploadBase.SizeLimitExceededException) e.getCause()).getPermittedSize() == getFileUpload().getPartHeaderSizeMax()) {
				throw new MultipartException("Multipart part header exceeds " + getFileUpload().getPartHeaderSizeMax() + " bytes", e.getCause());
			}
			throw e;
		}
	}

	/**
	 * multipart에 대한 parsing 결과(파일)에 대해 보안 검증을 수행한다.
	 * 검증에 실패하면 이미 만들어진 임시파일을 정리한 뒤 예외를 다시 던진다.
	 * (MultipartFilter 는 파싱 결과를 받지 못하면 cleanupMultipart 를 호출하지 않으므로 여기서 정리한다)
	 */
	@Override
	protected MultipartParsingResult parseFileItems(List<FileItem> fileItems, String encoding) {
		MultipartParsingResult result = super.parseFileItems(fileItems, encoding);

		try {
			// 파일 업로드 보안 검증 수행
			validateUploadedFiles(result.getMultipartFiles());
		} catch (RuntimeException e) {
			cleanupFileItems(result.getMultipartFiles());
			throw e;
		}

		return result;
	}

	/**
	 * 업로드된 파일들의 보안 검증을 수행한다.
	 *
	 * @param fileMap 필드명별 업로드 파일 목록
	 * @throws SecurityException 보안 검증 실패 시
	 */
	private void validateUploadedFiles(MultiValueMap<String, MultipartFile> fileMap) throws SecurityException {
		String whiteListFileUploadExtensions = EgovProperties.getProperty("Globals.fileUpload.Extensions");

		// 파일 개수 제한 검증 추가
		validateFileCount(fileMap);

		LOGGER.debug("File upload validation - Whitelist extensions: {}", whiteListFileUploadExtensions);

		for (Map.Entry<String, List<MultipartFile>> entry : fileMap.entrySet()) {
			String fieldName = entry.getKey();
			List<MultipartFile> files = entry.getValue();

			for (MultipartFile file : files) {
				if (file != null && !file.isEmpty()) {
					validateFile(file, whiteListFileUploadExtensions);
					LOGGER.debug("File validation passed for field [{}]: {} ({} bytes)",
						fieldName, file.getOriginalFilename(), file.getSize());
				}
			}
		}
	}

	/**
	 * 개별 파일의 보안 검증을 수행한다.
	 *
	 * @param file 검증할 파일
	 * @param whiteListFileUploadExtensions 허용된 파일 확장자 목록
	 * @throws SecurityException 보안 검증 실패 시
	 */
	private void validateFile(MultipartFile file, String whiteListFileUploadExtensions) throws SecurityException {
		String fileName = file.getOriginalFilename();

		if (fileName == null || fileName.trim().isEmpty()) {
			LOGGER.warn("File name is null or empty");
			throw new SecurityException("File name is null or empty");
		}

		String fileExtension = EgovFileUploadUtil.getFileExtension(fileName);
		LOGGER.debug("Validating file: {} with extension: {}", fileName, fileExtension);

		// 확장자가 없는 경우 처리 불가
		if (fileExtension == null || fileExtension.trim().isEmpty()) {
			LOGGER.warn("File extension not found for file: {}", fileName);
			throw new SecurityException("[No file extension] File extension not allowed.");
		}

		// 화이트리스트 검증
		if (whiteListFileUploadExtensions != null && !whiteListFileUploadExtensions.trim().isEmpty()) {
			String[] allowedExtensions = whiteListFileUploadExtensions.split(",");
			boolean isAllowed = false;

			for (String allowedExt : allowedExtensions) {
				String trimmedExt = allowedExt.trim().toLowerCase();
				// 점(.)으로 시작하는 경우 제거
				if (trimmedExt.startsWith(".")) {
					trimmedExt = trimmedExt.substring(1);
				}
				if (trimmedExt.equals(fileExtension.toLowerCase())) {
					isAllowed = true;
					break;
				}
			}

			if (!isAllowed) {
				LOGGER.warn("File extension [{}] not allowed for file: {}", fileExtension, fileName);
				throw new SecurityException("[" + fileExtension + "] File extension not allowed.");
			}
		} else {
			// 화이트리스트 미설정 시 업로드를 허용하지 않는다(fail-closed).
			LOGGER.warn("No file extension whitelist configured (Globals.fileUpload.Extensions)");
			throw new SecurityException("File extension whitelist is not configured.");
		}

		// 파일 크기 검증 (기본값: 100MB)
		long maxFileSize = getMaxFileSize();
		if (file.getSize() > maxFileSize) {
			LOGGER.warn("File size [{}] exceeds maximum allowed size [{}] for file: {}",
				file.getSize(), maxFileSize, fileName);
			// 크기 초과는 413(Payload Too Large) 으로 응답하도록 MaxUploadSizeExceededException 으로 알린다.
			throw new MaxUploadSizeExceededException(maxFileSize);
		}
	}

	/**
	 * 파일 개수 제한을 검증한다.
	 *
	 * @param fileMap 필드명별 업로드 파일 목록
	 * @throws SecurityException 파일 개수 제한 초과 시
	 */
	private void validateFileCount(MultiValueMap<String, MultipartFile> fileMap) throws SecurityException {
		int totalFileCount = 0;

		// 실제 파일이 업로드된 개수만 계산 (빈 파일 제외)
		for (List<MultipartFile> files : fileMap.values()) {
			for (MultipartFile file : files) {
				if (file != null && !file.isEmpty()) {
					totalFileCount++;
				}
			}
		}

		int maxFileCount = getMaxFileCount();
		if (totalFileCount > maxFileCount) {
			LOGGER.warn("File count [{}] exceeds maximum allowed count [{}]", totalFileCount, maxFileCount);
			throw new SecurityException("File count exceeds maximum allowed count: " + totalFileCount + " > " + maxFileCount);
		}

		LOGGER.debug("File count validation passed: {} files (max: {})", totalFileCount, maxFileCount);
	}

	/**
	 * 최대 파일 개수를 반환한다.
	 *
	 * @return 최대 파일 개수
	 */
	private int getMaxFileCount() {
		String maxFileCountStr = EgovProperties.getProperty("Globals.fileUpload.maxFileCount");
		if (StringUtils.hasText(maxFileCountStr)) {
			try {
				return Integer.parseInt(maxFileCountStr);
			} catch (NumberFormatException e) {
				LOGGER.warn("Invalid maxFileCount configuration: {}, using default", maxFileCountStr);
			}
		}
		// 기본값: 10개
		return 10;
	}

	/**
	 * 최대 파일 크기를 반환한다.
	 *
	 * @return 최대 파일 크기 (바이트)
	 */
	private long getMaxFileSize() {
		String maxFileSizeStr = EgovProperties.getProperty("Globals.fileUpload.maxFileSize");
		if (StringUtils.hasText(maxFileSizeStr)) {
			try {
				return Long.parseLong(maxFileSizeStr);
			} catch (NumberFormatException e) {
				LOGGER.warn("Invalid maxFileSize configuration: {}, using default", maxFileSizeStr);
			}
		}
		// 기본값: 100MB
		return 100 * 1024 * 1024;
	}

	/**
	 * multipart 요청이 완료된 후 정리 작업을 수행한다.
	 *
	 * @param request HTTP 요청
	 */
	@Override
	public void cleanupMultipart(MultipartHttpServletRequest request) {
		try {
			super.cleanupMultipart(request);
			LOGGER.debug("Multipart cleanup completed successfully");
		} catch (MultipartException e) { // 26.03.04 KISA 보안취약점 조치 : 구체적 Exception 추가
			LOGGER.error("Error during multipart cleanup: {}", e.getMessage(), e);
		}
	}

	/**
	 * 요청이 multipart 요청인지 확인한다.
	 *
	 * @param request HTTP 요청
	 * @return multipart 요청 여부
	 */
	@Override
	public boolean isMultipart(HttpServletRequest request) {
		boolean isMultipart = super.isMultipart(request);
		LOGGER.debug("Request isMultipart check result: {}", isMultipart);
		return isMultipart;
	}
}
