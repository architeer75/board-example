package com.example.base.utils;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.AccessibleObject;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import org.dhatim.fastexcel.BorderStyle;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.dhatim.fastexcel.reader.Cell;
import org.dhatim.fastexcel.reader.CellType;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;

import com.example.base.annotation.ExcelColumn;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.exception.ExcelValidationException;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;

/**
 * ExcelUtils.java
 * @Description
 * <pre>
 *     엑셀(xlsx) 다운로드/업로드 유틸
 *
 *     [다운로드] download / write / template
 *       - VO 의 @ExcelColumn 이 붙은 필드/getter 만 열로 만든다. (첫 행 = 헤더)
 *       - 라이브러리 : FastExcel (org.dhatim:fastexcel). Apache POI 없이 xlsx 를 스트리밍으로 쓰므로
 *         행이 많아도 메모리를 거의 쓰지 않고 POI(SXSSF)보다 빠르며 의존성이 작다.
 *       - 서식 : 파일을 가볍게 하도록 헤더(배경색·굵게·가운데)와 테두리, 날짜 표시 형식만 지정한다.
 *         헤더 행은 틀 고정, 자동 필터를 건다. @ExcelColumn(comment) 가 있으면 헤더 셀에 메모를 단다.
 *       - 한글 : xlsx 는 내부가 UTF-8 XML 이므로 내용은 깨지지 않는다. (CSV 와 달리 BOM 불필요)
 *         파일명은 Content-Disposition 의 filename*=UTF-8''(RFC 5987/6266) 로 내려 브라우저가 한글 그대로 저장한다.
 *       - 문자열은 항상 문자열 셀로 쓰므로 "=..." 로 시작하는 값도 수식으로 실행되지 않는다.
 *       - 업로드 양식(template)은 데이터 없이 헤더만 있는 같은 형식의 파일이다.
 *
 *     [업로드] read
 *       - 라이브러리 : FastExcel Reader (org.dhatim:fastexcel-reader). 첫 번째 시트를 스트리밍으로 읽는다.
 *       - 첫 행(헤더)의 열 이름으로 @ExcelColumn(header) 열을 찾으므로 열 순서가 바뀌어도 되고, 모르는 열은 무시한다.
 *       - 검증 순서 (앞 단계에서 실패하면 BusinessException 으로 바로 끝난다)
 *           1) 파일      : 확장자 .xlsx, xlsx(OOXML)로 읽을 수 있는지    → EXCEL_INVALID_FILE
 *           2) 양식      : 헤더에 모든 @ExcelColumn 열이 있는지          → EXCEL_INVALID_HEADER
 *           3) 데이터 수 : 빈 행을 뺀 데이터가 1 행 이상, maxRows 이하   → EXCEL_NO_DATA / EXCEL_UPLOAD_ROW_LIMIT_EXCEEDED
 *           4) 값        : 타입 변환(Y/N, 숫자, 날짜) + Bean Validation(@NotBlank, @Size ...)
 *                          → 모든 행의 오류를 모아 ExcelValidationException (EXCEL_VALIDATION_FAILED, 행·열·메시지 목록)
 *       - 문자열은 앞뒤 공백을 지우며, 빈 문자열은 null 로 넣는다. (@NotBlank 로 필수 입력 검사)
 *
 *     사용 예)
 *       ExcelUtils.download(response, ExcelUtils.fileName("게시글_엑셀_다운로드"), BoardPostVo.class, rows);
 *       ExcelUtils.template(response, "게시글_엑셀_업로드_양식.xlsx", BoardPostExcelVo.class);
 *       List&lt;ExcelRow&lt;BoardPostExcelVo&gt;&gt; rows =
 *           ExcelUtils.read(file, BoardPostExcelVo.class, 100, validator);
 * </pre>
 * @Author iwlee
 * @Since 2026.11.10
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.10        iwlee               최초 생성
 * 2026.11.11        iwlee               엑셀 업로드(read, 검증) 및 업로드 양식(template), 헤더 메모 추가
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@Slf4j
public final class ExcelUtils {

	/** xlsx MIME 타입 */
	public static final String CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

	/** 시트 1개에 넣을 수 있는 최대 데이터 행 수 (엑셀 한도 1,048,576 행 - 헤더 1 행) */
	public static final int MAX_DATA_ROWS = 1_048_575;

	/** 파일명 날짜의 기준 시간대 */
	public static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

	/** 업로드 값 오류 메시지 키 (messages*.properties) */
	public static final String MSG_INVALID_BOOLEAN = "excel.invalid.boolean";
	public static final String MSG_INVALID_NUMBER = "excel.invalid.number";
	public static final String MSG_INVALID_INTEGER = "excel.invalid.integer";
	public static final String MSG_INVALID_DATE = "excel.invalid.date";
	public static final String MSG_INVALID_CELL = "excel.invalid.cell";

	private static final String EXTENSION = ".xlsx";
	private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

	/** 셀 하나에 넣을 수 있는 최대 문자 수 (엑셀 한도) */
	private static final int MAX_CELL_LENGTH = 32_767;
	private static final int MAX_SHEET_NAME_LENGTH = 31;
	private static final int FLUSH_INTERVAL = 1_000;
	private static final double MIN_WIDTH = 8;

	/** 색상은 ARGB 8자리 (OOXML 규격, 앞의 FF = 불투명) */
	private static final String HEADER_FILL = "FFD9E1F2";
	private static final String BORDER_COLOR = "FFA6A6A6";
	private static final String DATE_FORMAT = "yyyy-mm-dd";
	private static final String DATE_TIME_FORMAT = "yyyy-mm-dd hh:mm:ss";

	private static final String APP_NAME = "board";
	/** FastExcel 은 앱 버전을 "숫자.숫자" 형식만 허용한다. */
	private static final String APP_VERSION = "1.0";

	private static final Map<Class<?>, List<Column>> COLUMN_CACHE = new ConcurrentHashMap<>();
	private static final Map<Method, Method> SETTER_CACHE = new ConcurrentHashMap<>();

	private ExcelUtils() {
	}

	/**
	 * 오늘(Asia/Seoul) 날짜를 붙인 엑셀 파일명을 만든다.
	 * 예: {@code fileName("게시글_엑셀_다운로드")} → 게시글_엑셀_다운로드_20261110.xlsx
	 * @param baseName 날짜와 확장자를 뺀 파일명
	 * @return 파일명 ({@code baseName_yyyyMMdd.xlsx})
	 */
	public static String fileName(String baseName) {
		return fileName(baseName, LocalDate.now(ZONE));
	}

	/**
	 * 지정한 날짜를 붙인 엑셀 파일명을 만든다. (테스트에서 날짜를 고정할 때 쓴다)
	 * @param baseName 날짜와 확장자를 뺀 파일명
	 * @param date 파일명에 붙일 날짜
	 * @return 파일명 ({@code baseName_yyyyMMdd.xlsx})
	 */
	public static String fileName(String baseName, LocalDate date) {
		return baseName + "_" + FILE_DATE.format(date) + EXTENSION;
	}

	/**
	 * 엑셀 파일을 HTTP 응답으로 내려보낸다. 시트 이름은 파일명(확장자, 날짜 제외)이다.
	 * 응답 본문을 쓰기 시작하면 오류 응답(JSON)으로 바꿀 수 없으므로, 건수 제한 등은 호출 전에 검사한다.
	 * 응답이 아직 브라우저로 나가기 전(버퍼 안)에 실패하면 응답을 JSON 오류용으로 되돌려 ExceptionAdvice 가 쓰게 한다.
	 * @param <T> 행 타입 ({@code @ExcelColumn} 이 붙은 VO)
	 * @param response 엑셀 파일을 내려보낼 응답
	 * @param fileName 내려받을 파일명 (확장자 포함)
	 * @param type 행 타입 (열 구성을 읽는다)
	 * @param rows 쓸 행 목록
	 * @throws IOException 응답에 쓰지 못한 경우
	 */
	public static <T> void download(HttpServletResponse response, String fileName, Class<T> type,
		List<? extends T> rows) throws IOException {
		columnsOf(type); // 열 정의 오류는 응답 헤더를 바꾸기 전에 낸다.
		ContentDisposition disposition = ContentDisposition.attachment()
			.filename(fileName, StandardCharsets.UTF_8)
			.build();
		response.setContentType(CONTENT_TYPE);
		response.setHeader(HttpHeaders.CONTENT_DISPOSITION, disposition.toString());
		response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
		try {
			write(response.getOutputStream(), sheetName(fileName), type, rows);
		} catch (RuntimeException | LinkageError e) {
			// Content-Type 이 xlsx 로 남아 있으면 Spring 이 오류 JSON 을 쓰지 못해 빈 500 이 나간다.
			if (!response.isCommitted()) {
				response.resetBuffer();
				response.setContentType(MediaType.APPLICATION_JSON_VALUE);
				response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "inline");
			}
			// 클래스 로딩 실패(라이브러리 누락 등)도 500 INTERNAL_ERROR 로 응답되도록 예외로 감싼다.
			throw e instanceof RuntimeException runtime ? runtime
				: new IllegalStateException("엑셀 파일을 만들지 못했습니다: " + e, e);
		}
	}

	/**
	 * 업로드 양식(헤더만 있는 xlsx)을 내려보낸다. 헤더 셀에는 {@code @ExcelColumn(comment)} 입력 안내 메모가 달린다.
	 * 사용자는 이 파일의 2행부터 데이터를 채워 다시 업로드한다. (read)
	 * @param <T> 행 타입 ({@code @ExcelColumn} 이 붙은 VO)
	 * @param response 양식을 내려보낼 응답
	 * @param fileName 내려받을 파일명 (확장자 포함)
	 * @param type 행 타입 (헤더와 안내 메모를 읽는다)
	 * @throws IOException 응답에 쓰지 못한 경우
	 */
	public static <T> void template(HttpServletResponse response, String fileName, Class<T> type) throws IOException {
		download(response, fileName, type, List.of());
	}

	/**
	 * 엑셀 파일을 스트림에 쓴다. 스트림은 닫지 않는다.
	 * @param <T> 행 타입 ({@code @ExcelColumn} 이 붙은 VO)
	 * @param out 엑셀 파일을 쓸 스트림
	 * @param sheetName 시트 이름
	 * @param type 행 타입 (열 구성을 읽는다)
	 * @param rows 쓸 행 목록
	 * @throws IOException 스트림에 쓰지 못한 경우
	 */
	public static <T> void write(OutputStream out, String sheetName, Class<T> type, List<? extends T> rows)
		throws IOException {
		if (rows.size() > MAX_DATA_ROWS) {
			throw new IllegalArgumentException("엑셀 시트 최대 행 수(" + MAX_DATA_ROWS + ")를 넘었습니다: " + rows.size());
		}
		List<Column> columns = columnsOf(type);
		Workbook workbook = new Workbook(out, APP_NAME, APP_VERSION);
		Worksheet sheet = workbook.newWorksheet(sheetName);

		for (int col = 0; col < columns.size(); col++) {
			Column column = columns.get(col);
			sheet.width(col, column.width());
			sheet.value(0, col, column.header());
			sheet.style(0, col)
				.bold()
				.fillColor(HEADER_FILL)
				.horizontalAlignment("center")
				.borderStyle(BorderStyle.THIN)
				.borderColor(BORDER_COLOR)
				.set();
			if (!column.comment().isEmpty()) {
				sheet.comment(0, col, column.comment());
			}
		}
		sheet.freezePane(0, 1);
		sheet.setAutoFilter(0, 0, columns.size() - 1);

		int rowIdx = 1;
		for (T row : rows) {
			for (int col = 0; col < columns.size(); col++) {
				writeCell(sheet, rowIdx, col, columns.get(col), columns.get(col).read(row));
			}
			if (rowIdx % FLUSH_INTERVAL == 0) {
				sheet.flush();
			}
			rowIdx++;
		}
		workbook.finish();
	}

	/** 값을 쓰고 테두리를 긋는다. 값이 없어도 테두리는 그어 표 모양을 유지한다. */
	private static void writeCell(Worksheet sheet, int row, int col, Column column, Object value) {
		String format = column.format();
		if (value != null) {
			String defaultFormat = writeValue(sheet, row, col, value);
			format = format.isEmpty() ? defaultFormat : format;
		}
		var style = sheet.style(row, col).borderStyle(BorderStyle.THIN).borderColor(BORDER_COLOR);
		if (!format.isEmpty()) {
			style.format(format);
		}
		style.set();
	}

	/** 값을 셀에 쓰고, 그 값에 맞는 기본 표시 형식(날짜만, 나머지는 "")을 돌려준다. */
	private static String writeValue(Worksheet sheet, int row, int col, Object value) {
		switch (value) {
			case Number number -> sheet.value(row, col, number);
			case Boolean bool -> sheet.value(row, col, bool ? "Y" : "N");
			case LocalDateTime dateTime -> {
				sheet.value(row, col, dateTime);
				return DATE_TIME_FORMAT;
			}
			case LocalDate date -> {
				sheet.value(row, col, date);
				return DATE_FORMAT;
			}
			case ZonedDateTime dateTime -> {
				sheet.value(row, col, dateTime);
				return DATE_TIME_FORMAT;
			}
			case Instant instant -> {
				sheet.value(row, col, instant);
				return DATE_TIME_FORMAT;
			}
			case Date date -> {
				sheet.value(row, col, date);
				return DATE_TIME_FORMAT;
			}
			case Enum<?> constant -> sheet.value(row, col, constant.name());
			default -> sheet.value(row, col, truncate(value.toString()));
		}
		return "";
	}

	// ------------------------------------------------------------------------------------------
	// 업로드 (읽기 + 검증)
	// ------------------------------------------------------------------------------------------

	/**
	 * 업로드 파일명이 .xlsx 인지 확인한다. (대소문자 무시)
	 * @param fileName 업로드 파일명 (null 가능)
	 * @return .xlsx 이면 true
	 */
	public static boolean isXlsxFileName(String fileName) {
		return fileName != null && fileName.toLowerCase(Locale.ROOT).endsWith(EXTENSION);
	}

	/**
	 * 업로드한 엑셀(xlsx)의 첫 번째 시트를 읽어 type 객체 목록으로 바꾸고 검증한다. (검증 순서는 클래스 설명 참고)
	 * 하나라도 실패하면 아무 행도 돌려주지 않고 예외를 던지므로, 호출한 쪽은 돌려받은 행을 그대로 등록하면 된다.
	 * @param <T> 행 타입 ({@code @ExcelColumn} 이 붙은 VO)
	 * @param file 업로드 파일 (.xlsx)
	 * @param type {@code @ExcelColumn} 이 붙은 업로드 VO (인자 없는 생성자 필요)
	 * @param maxRows 허용하는 최대 데이터 행 수 (빈 행 제외)
	 * @param validator Bean Validation (Spring 이 메시지소스로 메시지를 만드는 Validator 를 주입받아 넘긴다)
	 * @return 엑셀 행 번호(1부터, 헤더가 1행)와 값
	 * @throws BusinessException 파일·양식·건수 오류 (EXCEL_INVALID_FILE, EXCEL_INVALID_HEADER, EXCEL_NO_DATA,
	 *     EXCEL_UPLOAD_ROW_LIMIT_EXCEEDED)
	 * @throws ExcelValidationException 값 오류가 있는 경우 (EXCEL_VALIDATION_FAILED, 모든 행의 오류 목록)
	 */
	public static <T> List<ExcelRow<T>> read(MultipartFile file, Class<T> type, int maxRows, Validator validator) {
		if (file == null || file.isEmpty() || !isXlsxFileName(file.getOriginalFilename())) {
			throw new BusinessException(ErrorCode.EXCEL_INVALID_FILE);
		}
		try (InputStream in = file.getInputStream()) {
			return read(in, type, maxRows, validator);
		} catch (IOException e) {
			log.warn("업로드 파일을 읽지 못했습니다: {}", e.toString());
			throw new BusinessException(ErrorCode.EXCEL_INVALID_FILE);
		}
	}

	/**
	 * xlsx 스트림을 읽어 행마다 VO 로 바꾸고 검증한다. 파일명(확장자) 검사는 하지 않으며 스트림은 닫지 않는다.
	 * @param <T> 행 타입 ({@code @ExcelColumn} 이 붙은 VO)
	 * @param in 읽을 xlsx 스트림
	 * @param type 행 타입 (헤더로 열을 찾는다)
	 * @param maxRows 최대 데이터 행 수 (넘으면 오류)
	 * @param validator Bean Validation 검증기
	 * @return 읽은 행 목록 (행 번호와 VO)
	 */
	public static <T> List<ExcelRow<T>> read(InputStream in, Class<T> type, int maxRows, Validator validator) {
		List<Column> columns = columnsOf(type);
		ParseResult<T> parsed;
		try (ReadableWorkbook workbook = new ReadableWorkbook(in);
			Stream<Row> rows = workbook.getFirstSheet().openStream()) {
			parsed = parse(rows.iterator(), type, columns, maxRows, validator);
		} catch (BusinessException e) {
			throw e;
		} catch (IOException | RuntimeException e) {
			// zip 이 아닌 파일, 구형 .xls(OLE2), 암호가 걸린 파일, 손상된 파일 등
			log.warn("xlsx 로 읽을 수 없는 파일입니다: {}", e.toString());
			throw new BusinessException(ErrorCode.EXCEL_INVALID_FILE);
		}

		if (parsed.dataRowCount() == 0) {
			throw new BusinessException(ErrorCode.EXCEL_NO_DATA);
		}
		if (parsed.dataRowCount() > maxRows) {
			throw new BusinessException(ErrorCode.EXCEL_UPLOAD_ROW_LIMIT_EXCEEDED, maxRows, parsed.dataRowCount());
		}
		if (!parsed.errors().isEmpty()) {
			throw new ExcelValidationException(parsed.errors());
		}
		return parsed.rows();
	}

	/** 헤더를 확인하고 데이터 행을 변환·검증한다. 행 수가 maxRows 를 넘으면 넘는 행은 세기만 한다. */
	private static <T> ParseResult<T> parse(Iterator<Row> rows, Class<T> type, List<Column> columns, int maxRows,
		Validator validator) {
		Map<Column, Integer> cellIndex = headerIndex(rows.hasNext() ? rows.next() : null, columns);
		Map<String, Column> byProperty = new HashMap<>();
		columns.forEach(column -> byProperty.put(column.property(), column));

		List<ExcelRow<T>> result = new ArrayList<>();
		List<RowError> errors = new ArrayList<>();
		int count = 0;
		while (rows.hasNext()) {
			Row row = rows.next();
			if (isBlankRow(row, cellIndex)) {
				continue; // 지웠던 행, 서식만 남은 행 등은 데이터로 보지 않는다.
			}
			count++;
			if (count > maxRows) {
				continue;
			}
			T target = newInstance(type);
			List<RowError> rowErrors = new ArrayList<>();
			Set<String> failed = new HashSet<>();
			for (Column column : columns) {
				try {
					Object value = convert(cell(row, cellIndex.get(column)), column.valueType());
					if (value != null) {
						column.write(target, value);
					}
				} catch (InvalidCellException e) {
					failed.add(column.property());
					rowErrors.add(new RowError(row.getRowNum(), column.header(), e.message()));
				}
			}
			for (ConstraintViolation<T> violation : validator.validate(target)) {
				String property = violation.getPropertyPath().toString();
				if (failed.contains(property)) {
					continue; // 타입 변환에 실패한 열은 변환 오류만 알린다.
				}
				Column column = byProperty.get(property);
				rowErrors.add(new RowError(row.getRowNum(), column == null ? property : column.header(),
					new DefaultMessageSourceResolvable(null, null, violation.getMessage())));
			}
			// 한 행 안에서는 엑셀 열 순서대로 보여 준다. (Bean Validation 결과는 순서가 없다)
			rowErrors.sort(Comparator.comparingInt(error -> headerPosition(columns, error.column())));
			errors.addAll(rowErrors);
			result.add(new ExcelRow<>(row.getRowNum(), target));
		}
		return new ParseResult<>(List.copyOf(result), List.copyOf(errors), count);
	}

	/** 헤더 행에서 각 열의 셀 위치를 찾는다. 하나라도 없으면 업로드 양식이 아니다. */
	private static Map<Column, Integer> headerIndex(Row header, List<Column> columns) {
		Map<String, Integer> positions = new HashMap<>();
		if (header != null) {
			for (int i = 0; i < header.getCellCount(); i++) {
				String text = textOf(cell(header, i));
				if (text != null) {
					positions.putIfAbsent(text, i);
				}
			}
		}
		Map<Column, Integer> index = new LinkedHashMap<>();
		List<String> missing = new ArrayList<>();
		for (Column column : columns) {
			Integer position = positions.get(column.header());
			if (position == null) {
				missing.add(column.header());
			} else {
				index.put(column, position);
			}
		}
		if (!missing.isEmpty()) {
			throw new BusinessException(ErrorCode.EXCEL_INVALID_HEADER, String.join(", ", missing));
		}
		return index;
	}

	private static boolean isBlankRow(Row row, Map<Column, Integer> cellIndex) {
		for (Integer i : cellIndex.values()) {
			Cell cell = cell(row, i);
			if (cell != null && cell.getType() != CellType.EMPTY
				&& (cell.getType() != CellType.STRING || !cell.asString().isBlank())) {
				return false;
			}
		}
		return true;
	}

	private static Cell cell(Row row, int index) {
		return index < row.getCellCount() ? row.getOptionalCell(index).orElse(null) : null;
	}

	private static int headerPosition(List<Column> columns, String header) {
		for (int i = 0; i < columns.size(); i++) {
			if (columns.get(i).header().equals(header)) {
				return i;
			}
		}
		return columns.size();
	}

	/** 셀 값을 필드 타입으로 바꾼다. 빈 셀은 null. 바꿀 수 없으면 InvalidCellException */
	static Object convert(Cell cell, Class<?> type) {
		if (cell == null || cell.getType() == CellType.EMPTY) {
			return null;
		}
		if (cell.getType() == CellType.ERROR) {
			throw new InvalidCellException(MSG_INVALID_CELL, "오류 값(#N/A 등)은 입력할 수 없습니다.");
		}
		if (type == String.class) {
			return textOf(cell);
		}
		if (type == Boolean.class || type == boolean.class) {
			return toBoolean(cell);
		}
		if (Number.class.isAssignableFrom(type) || type == int.class || type == long.class) {
			return toNumber(cell, type);
		}
		if (type == LocalDate.class || type == LocalDateTime.class) {
			return toDate(cell, type);
		}
		throw new IllegalStateException("엑셀 업로드에서 지원하지 않는 타입입니다: " + type.getName());
	}

	/** 셀의 표시 문자열 (앞뒤 공백 제거, 비어 있으면 null). 숫자 셀 1.0 → "1" */
	private static String textOf(Cell cell) {
		if (cell == null) {
			return null;
		}
		String text = switch (cell.getType()) {
			case STRING -> cell.asString();
			case NUMBER -> cell.asNumber().stripTrailingZeros().toPlainString();
			case BOOLEAN -> Boolean.TRUE.equals(cell.asBoolean()) ? "TRUE" : "FALSE";
			case FORMULA -> cell.getRawValue(); // 저장된 계산 결과
			default -> null;
		};
		if (text == null) {
			return null;
		}
		text = text.strip();
		return text.isEmpty() ? null : text;
	}

	/** Y/N (대소문자 무시), 엑셀 TRUE/FALSE. 빈 셀은 null */
	private static Boolean toBoolean(Cell cell) {
		if (cell.getType() == CellType.BOOLEAN) {
			return cell.asBoolean();
		}
		String text = textOf(cell);
		if (text == null) {
			return null;
		}
		return switch (text.toUpperCase(Locale.ROOT)) {
			case "Y", "TRUE" -> Boolean.TRUE;
			case "N", "FALSE" -> Boolean.FALSE;
			default -> throw new InvalidCellException(MSG_INVALID_BOOLEAN, "Y 또는 N 으로 입력해야 합니다.");
		};
	}

	private static Object toNumber(Cell cell, Class<?> type) {
		BigDecimal number;
		if (cell.getType() == CellType.NUMBER) {
			number = cell.asNumber();
		} else {
			String text = textOf(cell);
			if (text == null) {
				return null;
			}
			try {
				number = new BigDecimal(text.replace(",", ""));
			} catch (NumberFormatException e) {
				throw new InvalidCellException(MSG_INVALID_NUMBER, "숫자로 입력해야 합니다.");
			}
		}
		try {
			if (type == Integer.class || type == int.class) {
				return number.intValueExact();
			}
			if (type == Long.class || type == long.class) {
				return number.longValueExact();
			}
		} catch (ArithmeticException e) {
			throw new InvalidCellException(MSG_INVALID_INTEGER, "정수로 입력해야 합니다.");
		}
		if (type == Double.class) {
			return number.doubleValue();
		}
		return number;
	}

	/** 날짜 셀, 또는 yyyy-MM-dd / yyyy-MM-dd HH:mm:ss 문자열 */
	private static Object toDate(Cell cell, Class<?> type) {
		LocalDateTime dateTime;
		if (cell.getType() == CellType.NUMBER) {
			dateTime = cell.asDate();
		} else {
			String text = textOf(cell);
			if (text == null) {
				return null;
			}
			try {
				dateTime = text.length() <= DATE_FORMAT.length() ? LocalDate.parse(text).atStartOfDay()
					: LocalDateTime.parse(text.replace(' ', 'T'));
			} catch (DateTimeParseException e) {
				throw new InvalidCellException(MSG_INVALID_DATE, "날짜(yyyy-mm-dd)로 입력해야 합니다.");
			}
		}
		return type == LocalDate.class ? dateTime.toLocalDate() : dateTime;
	}

	private static <T> T newInstance(Class<T> type) {
		try {
			Constructor<T> constructor = type.getDeclaredConstructor();
			constructor.setAccessible(true);
			return constructor.newInstance();
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("엑셀 업로드 VO 는 인자 없는 생성자가 있어야 합니다: " + type.getName(), e);
		}
	}

	// ------------------------------------------------------------------------------------------
	// 열 정의
	// ------------------------------------------------------------------------------------------

	/**
	 * {@code @ExcelColumn} 이 붙은 열 목록을 순서대로 돌려준다. 클래스별로 한 번만 분석해 보관한다.
	 * @param type 행 타입
	 * @return 열 목록 (order 순)
	 */
	public static List<Column> columnsOf(Class<?> type) {
		return COLUMN_CACHE.computeIfAbsent(type, ExcelUtils::scanColumns);
	}

	/**
	 * 필드(프로퍼티) 이름에 해당하는 열의 헤더 이름을 찾는다.
	 * 예: {@code header(BoardPostExcelVo.class, "pinned")} → 공지
	 * @param type 행 타입
	 * @param property 필드(프로퍼티) 이름
	 * @return 헤더 이름
	 */
	public static String header(Class<?> type, String property) {
		return columnsOf(type).stream()
			.filter(column -> column.property().equals(property))
			.map(Column::header)
			.findFirst()
			.orElse(property);
	}

	private static List<Column> scanColumns(Class<?> type) {
		Deque<Class<?>> hierarchy = new ArrayDeque<>();
		for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
			hierarchy.push(c);
		}
		List<Column> columns = new ArrayList<>();
		for (Class<?> c : hierarchy) {
			for (Field field : c.getDeclaredFields()) {
				ExcelColumn annotation = field.getAnnotation(ExcelColumn.class);
				if (annotation != null && !Modifier.isStatic(field.getModifiers())) {
					columns.add(new Column(annotation, accessible(field), columns.size()));
				}
			}
			for (Method method : c.getDeclaredMethods()) {
				ExcelColumn annotation = method.getAnnotation(ExcelColumn.class);
				if (annotation == null || method.isBridge()) {
					continue;
				}
				if (method.getParameterCount() != 0 || method.getReturnType() == void.class
					|| Modifier.isStatic(method.getModifiers())) {
					throw new IllegalStateException("@ExcelColumn 은 인자 없는 getter 에만 붙일 수 있습니다: " + method);
				}
				columns.add(new Column(annotation, accessible(method), columns.size()));
			}
		}
		if (columns.isEmpty()) {
			throw new IllegalArgumentException("@ExcelColumn 이 붙은 필드/getter 가 없습니다: " + type.getName());
		}
		columns.sort(Comparator.comparingInt(Column::order).thenComparingInt(Column::index));
		return List.copyOf(columns);
	}

	private static <A extends AccessibleObject> A accessible(A member) {
		member.setAccessible(true);
		return member;
	}

	/**
	 * 파일명으로 시트 이름을 만든다. 확장자와 날짜를 빼고, 엑셀이 허용하지 않는 문자({@code []:*?/\})를 바꾼다. (최대 31자)
	 * @param fileName 파일명
	 * @return 시트 이름
	 */
	public static String sheetName(String fileName) {
		String name = fileName.endsWith(EXTENSION) ? fileName.substring(0, fileName.length() - EXTENSION.length())
			: fileName;
		name = name.replaceFirst("_\\d{8}$", "").replaceAll("[\\[\\]:*?/\\\\]", "_");
		if (name.isBlank()) {
			name = "Sheet1";
		}
		return name.length() > MAX_SHEET_NAME_LENGTH ? name.substring(0, MAX_SHEET_NAME_LENGTH) : name;
	}

	/**
	 * 헤더 길이로 열 너비를 정한다. 한글 등 전각 문자는 2칸으로 센다.
	 * @param header 헤더 이름
	 * @return 열 너비 (문자 수 단위)
	 */
	public static double headerWidth(String header) {
		double width = 2;
		for (int i = 0; i < header.length(); i++) {
			width += header.charAt(i) < 0x1100 ? 1 : 2;
		}
		return Math.max(MIN_WIDTH, width);
	}

	private static String truncate(String text) {
		return text.length() > MAX_CELL_LENGTH ? text.substring(0, MAX_CELL_LENGTH) : text;
	}

	/** getter 에 짝이 되는 setter (setXxx(타입)). 없으면 업로드에 쓸 수 없는 열이다. */
	private static Method setterOf(Method getter) {
		return SETTER_CACHE.computeIfAbsent(getter, g -> {
			String name = "set" + Character.toUpperCase(propertyOf(g).charAt(0)) + propertyOf(g).substring(1);
			for (Class<?> c = g.getDeclaringClass(); c != null && c != Object.class; c = c.getSuperclass()) {
				try {
					return accessible(c.getDeclaredMethod(name, g.getReturnType()));
				} catch (NoSuchMethodException e) {
					// 상위 클래스에서 찾는다.
				}
			}
			throw new IllegalStateException("엑셀 업로드 열에 setter 가 없습니다: " + g);
		});
	}

	/** getXxx / isXxx → xxx */
	private static String propertyOf(Method getter) {
		String name = getter.getName();
		int prefix = name.startsWith("get") ? 3 : name.startsWith("is") ? 2 : 0;
		if (prefix == 0 || name.length() == prefix) {
			return name;
		}
		return Character.toLowerCase(name.charAt(prefix)) + name.substring(prefix + 1);
	}

	/** 엑셀 열 하나 (필드 또는 getter) */
	public record Column(String header, int order, double width, String format, String comment,
		AccessibleObject member, int index) {

		Column(ExcelColumn annotation, AccessibleObject member, int index) {
			this(annotation.header(), annotation.order(),
				annotation.width() > 0 ? annotation.width() : headerWidth(annotation.header()),
				annotation.format(), annotation.comment(), member, index);
		}

		/**
		 * 열에 해당하는 필드 이름을 돌려준다. Bean Validation 오류를 열에 연결할 때 쓴다.
		 * @return 필드 이름 (getter 이면 프로퍼티 이름)
		 */
		public String property() {
			return member instanceof Field field ? field.getName() : propertyOf((Method)member);
		}

		/**
		 * 열 값의 타입을 돌려준다.
		 * @return 필드 타입 또는 getter 반환 타입
		 */
		public Class<?> valueType() {
			return member instanceof Field field ? field.getType() : ((Method)member).getReturnType();
		}

		Object read(Object row) {
			try {
				return member instanceof Field field ? field.get(row) : ((Method)member).invoke(row);
			} catch (IllegalAccessException | InvocationTargetException e) {
				throw new IllegalStateException("엑셀 값을 읽지 못했습니다: " + member, e);
			}
		}

		void write(Object target, Object value) {
			try {
				if (member instanceof Field field) {
					field.set(target, value);
				} else {
					setterOf((Method)member).invoke(target, value);
				}
			} catch (IllegalAccessException | InvocationTargetException e) {
				throw new IllegalStateException("엑셀 값을 넣지 못했습니다: " + member, e);
			}
		}
	}

	/**
	 * 업로드한 엑셀의 데이터 행
	 * @param rowNum 엑셀 행 번호 (1부터, 헤더가 1행이므로 데이터는 2행부터)
	 * @param data   행 값
	 */
	public record ExcelRow<T>(int rowNum, T data) {
	}

	/**
	 * 업로드 값 오류 한 건
	 * @param row     엑셀 행 번호 (1부터)
	 * @param column  열 이름 (헤더)
	 * @param message 오류 메시지 (메시지 키 + 기본 문구, 응답 언어는 ExceptionAdvice 가 정한다)
	 */
	public record RowError(int row, String column, MessageSourceResolvable message) {

		/**
		 * 메시지소스 키로 행·열 오류를 만든다.
		 * @param row 행 번호 (엑셀 행, 1부터)
		 * @param column 열 이름 (헤더)
		 * @param code 메시지소스 키
		 * @param defaultMessage 키가 없을 때 쓰는 문구
		 * @param args 메시지 인자
		 * @return 행·열 오류
		 */
		public static RowError of(int row, String column, String code, String defaultMessage, Object... args) {
			return new RowError(row, column, new DefaultMessageSourceResolvable(new String[] {code}, args,
				defaultMessage));
		}
	}

	private record ParseResult<T>(List<ExcelRow<T>> rows, List<RowError> errors, int dataRowCount) {
	}

	/** 셀 값을 필드 타입으로 바꿀 수 없음 (행·열 정보는 호출한 쪽이 붙인다) */
	static final class InvalidCellException extends RuntimeException {

		private final transient MessageSourceResolvable message;

		InvalidCellException(String code, String defaultMessage) {
			super(code, null, false, false);
			this.message = new DefaultMessageSourceResolvable(new String[] {code}, null, defaultMessage);
		}

		MessageSourceResolvable message() {
			return message;
		}
	}
}
