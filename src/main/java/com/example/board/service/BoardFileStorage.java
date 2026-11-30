package com.example.board.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.properties.BoardFileProperties;
import com.example.board.domain.BoardFileVo;

import lombok.extern.slf4j.Slf4j;

/**
 * BoardFileStorage.java
 * @Description
 * <pre>
 *     첨부 파일 물리 저장소
 *       - 저장 위치 : {board.file.upload-dir}/yyyy/MM/dd/ (없으면 생성)
 *       - 파일명    : 첨부 시점의 UNIX Epoch 초 + 원본 확장자 (예: 가나다.txt → 1786665605.txt)
 *                     같은 초에 같은 폴더로 여러 파일이 들어오면 1786665605_1.txt 처럼 순번을 붙인다.
 *       - DB 트랜잭션이 롤백되면 저장한 파일을, 커밋되면 삭제 예약한 파일을 정리한다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.11.30        iwlee               XxxVo 타입 파라미터 이름을 xxxVo 로 통일
 * 2026.11.30        iwlee               XxxVo 타입 지역 변수 이름을 xxxVo 로 통일
 * </pre>
 */
@Slf4j
@Component
public class BoardFileStorage {

	/** 저장 폴더 (업로드 루트 아래 저장일 기준 yyyy/MM/dd, TB_BOARD_FILE.FILE_PATH) */
	private static final DateTimeFormatter DIR_FORMAT = DateTimeFormatter.ofPattern("yyyy/MM/dd");
	/** 경로 조작 문자가 섞인 확장자는 버린다. */
	private static final Pattern SAFE_EXT = Pattern.compile("^[A-Za-z0-9]{1,20}$");
	/** 원본 파일명 최대 길이 (TB_BOARD_FILE.ORIGIN_FILE_NAME) */
	private static final int MAX_ORIGIN_NAME_LENGTH = 255;
	/** 같은 초에 저장된 파일과 이름이 겹칠 때 순번을 붙여 다시 시도하는 최대 횟수 */
	private static final int MAX_NAME_RETRY = 1000;

	private final Path uploadRoot;
	private final Clock clock;

	/**
	 * 첨부 파일 저장소를 만든다. 파일명에 쓰는 시각은 시스템 시계를 쓴다.
	 * @param properties 첨부 파일 설정 (업로드 경로)
	 */
	@Autowired
	public BoardFileStorage(BoardFileProperties properties) {
		this(properties, Clock.systemDefaultZone());
	}

	/**
	 * 시계를 지정해 첨부 파일 저장소를 만든다. (테스트에서 저장 파일명을 고정할 때 쓴다)
	 * @param properties 첨부 파일 설정 (업로드 경로)
	 * @param clock 저장 파일명·폴더에 쓸 시계
	 */
	public BoardFileStorage(BoardFileProperties properties, Clock clock) {
		this.uploadRoot = properties.uploadDir().toAbsolutePath().normalize();
		this.clock = clock;
	}

	/**
	 * 파일을 저장하고 TB_BOARD_FILE 에 넣을 정보를 돌려준다. (postId 는 호출 측에서 지정)
	 * @param file 업로드한 파일
	 * @return 저장한 파일 정보 (원본 파일명, 저장 경로, 크기)
	 */
	public BoardFileVo store(MultipartFile file) {
		Instant now = clock.instant();
		String relativeDir = LocalDate.ofInstant(now, clock.getZone()).format(DIR_FORMAT);
		String originName = originFileName(file);
		String ext = extension(originName);

		try {
			Path dir = Files.createDirectories(uploadRoot.resolve(relativeDir));
			Path target = reserve(dir, now.getEpochSecond(), ext);
			try (InputStream in = file.getInputStream()) {
				Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException e) {
				Files.deleteIfExists(target);
				throw e;
			}

			BoardFileVo boardFileVo = new BoardFileVo();
			boardFileVo.setOriginFileName(originName);
			boardFileVo.setStoredFileName(target.getFileName().toString());
			boardFileVo.setFileExt(ext);
			boardFileVo.setFileSize(Files.size(target));
			boardFileVo.setContentType(StringUtils.truncate(file.getContentType(), 100));
			boardFileVo.setFilePath(relativeDir);
			log.info("첨부 파일 저장 '{}' -> {}", originName, target);
			return boardFileVo;
		} catch (IOException e) {
			log.error("첨부 파일 저장 실패 '{}'", originName, e);
			throw new BusinessException(ErrorCode.FILE_STORE_FAILED);
		}
	}

	/**
	 * 다운로드할 파일을 읽는다. 물리 파일이 없거나 업로드 루트를 벗어나면 404 FILE_NOT_FOUND
	 * @param boardFileVo 첨부 파일 정보
	 * @return 파일 리소스
	 */
	public Resource load(BoardFileVo boardFileVo) {
		Path path = resolve(boardFileVo);
		if (!Files.isRegularFile(path)) {
			log.warn("첨부 파일이 저장소에 없습니다: {}", path);
			throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
		}
		return new FileSystemResource(path);
	}

	/**
	 * 현재 트랜잭션이 커밋되지 않으면(롤백) 저장했던 파일을 지운다. 목록은 이후에 추가된 항목도 반영된다.
	 * @param storedFiles 이 트랜잭션에서 저장한 파일 목록
	 */
	public void deleteOnRollback(List<BoardFileVo> storedFiles) {
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			return;
		}
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int status) {
				if (status != STATUS_COMMITTED) {
					storedFiles.forEach(BoardFileStorage.this::deleteQuietly);
				}
			}
		});
	}

	/**
	 * 현재 트랜잭션이 커밋된 뒤 파일을 지운다. 트랜잭션 밖이면 바로 지운다.
	 * @param files 지울 파일 목록
	 */
	public void deleteAfterCommit(List<BoardFileVo> files) {
		if (files.isEmpty()) {
			return;
		}
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			files.forEach(this::deleteQuietly);
			return;
		}
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				files.forEach(BoardFileStorage.this::deleteQuietly);
			}
		});
	}

	private void deleteQuietly(BoardFileVo boardFileVo) {
		try {
			Files.deleteIfExists(resolve(boardFileVo));
		} catch (IOException | BusinessException e) {
			log.warn("첨부 파일 삭제 실패: {}/{}", boardFileVo.getFilePath(), boardFileVo.getStoredFileName(), e);
		}
	}

	private Path resolve(BoardFileVo boardFileVo) {
		Path path = uploadRoot.resolve(boardFileVo.getFilePath()).resolve(boardFileVo.getStoredFileName()).normalize();
		if (!path.startsWith(uploadRoot)) {
			throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
		}
		return path;
	}

	/** 이름이 겹치지 않는 빈 파일을 원자적으로 만들어 자리를 확보한다. */
	private Path reserve(Path dir, long epochSecond, String ext) throws IOException {
		String suffix = ext == null ? "" : "." + ext;
		for (int seq = 0; seq < MAX_NAME_RETRY; seq++) {
			String name = epochSecond + (seq == 0 ? "" : "_" + seq) + suffix;
			try {
				return Files.createFile(dir.resolve(name));
			} catch (FileAlreadyExistsException e) {
				// 같은 초에 저장된 파일이 있으면 다음 순번으로 시도한다.
			}
		}
		throw new IOException("저장할 파일명을 정하지 못했습니다. (epoch=" + epochSecond + ", dir=" + dir + ")");
	}

	/** 일부 브라우저가 보내는 전체 경로를 제거한 순수 파일명 */
	private static String originFileName(MultipartFile file) {
		String name = StringUtils.defaultString(file.getOriginalFilename()).replace('\\', '/');
		name = StringUtils.substringAfterLast("/" + name, "/").strip();
		if (name.isEmpty()) {
			name = "unnamed";
		}
		return StringUtils.truncate(name, MAX_ORIGIN_NAME_LENGTH);
	}

	private static String extension(String fileName) {
		int dot = fileName.lastIndexOf('.');
		if (dot <= 0 || dot == fileName.length() - 1) {
			return null;
		}
		String ext = fileName.substring(dot + 1);
		return SAFE_EXT.matcher(ext).matches() ? ext : null;
	}
}
