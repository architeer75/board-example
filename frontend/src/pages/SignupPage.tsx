import { useEffect, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toErrorCode, toErrorMessage, toFieldErrors } from '../api/client';
import { signup } from '../api/userApi';
import type { LoginRedirectState } from '../auth/AuthContext';
import { useAuth } from '../auth/AuthContext';
import AddressSearchModal from '../components/AddressSearchModal';
import Modal from '../components/Modal';
import PhotoInput from '../components/PhotoInput';
import UserPhoto from '../components/UserPhoto';
import type { Address, SignupForm } from '../types/board';
import { useObjectUrl } from '../utils/photo';

type Field = keyof SignupForm;
type FieldErrors = Partial<Record<Field, string>>;

/** 서버 UserSignupVo 와 같은 규칙 (최종 검증은 서버) */
const USER_ID_PATTERN = /^[a-z][a-z0-9._]{3,19}$/;
const PASSWORD_PATTERN = /^(?=.*[A-Za-z])(?=.*[0-9])\S{8,100}$/;
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const EMPTY_FORM: SignupForm = {
  userId: '',
  password: '',
  passwordConfirm: '',
  userName: '',
  email: '',
  roadAddrMgtNo: '',
  addressDetail: '',
};

function validate(form: SignupForm): FieldErrors {
  const errors: FieldErrors = {};
  if (!form.userId) {
    errors.userId = '아이디를 입력해 주세요.';
  } else if (!USER_ID_PATTERN.test(form.userId)) {
    errors.userId = '영문 소문자로 시작하고 영문 소문자, 숫자, 마침표(.), 밑줄(_)만 써서 4~20자로 입력해 주세요.';
  }
  if (!form.password) {
    errors.password = '비밀번호를 입력해 주세요.';
  } else if (!PASSWORD_PATTERN.test(form.password)) {
    errors.password = '공백 없이 영문과 숫자를 포함해 8~100자로 입력해 주세요.';
  }
  if (!form.passwordConfirm) {
    errors.passwordConfirm = '비밀번호를 한 번 더 입력해 주세요.';
  } else if (form.passwordConfirm !== form.password) {
    errors.passwordConfirm = '비밀번호가 일치하지 않습니다.';
  }
  if (!form.userName) {
    errors.userName = '사용자 이름을 입력해 주세요.';
  } else if (form.userName.length < 2 || form.userName.length > 50) {
    errors.userName = '2자 이상 50자 이하로 입력해 주세요.';
  }
  if (!form.email) {
    errors.email = '이메일을 입력해 주세요.';
  } else if (!EMAIL_PATTERN.test(form.email) || form.email.length > 100) {
    errors.email = '이메일 형식이 올바르지 않습니다.';
  }
  if (!form.roadAddrMgtNo) {
    errors.roadAddrMgtNo = '주소 검색으로 주소를 선택해 주세요.';
  }
  if (form.addressDetail.length > 100) {
    errors.addressDetail = '100자 이하로 입력해 주세요.';
  }
  return errors;
}

/** 서버의 사진 오류 코드 (사진 칸 아래에 보여 준다) */
const PHOTO_ERROR_CODES = ['PHOTO_INVALID_TYPE', 'PHOTO_SIZE_EXCEEDED', 'FILE_SIZE_EXCEEDED'];

/**
 * 회원 가입 화면. 가입하면 로그인 화면으로 보내 가입한 아이디로 로그인하게 한다.
 * 사진은 선택이다. 고르지 않으면 서버가 기본 사진(사람 실루엣)을 넣고, 화면도 같은 그림을 미리 보여 준다.
 */
export default function SignupPage() {
  const { user, resetSession } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState<SignupForm>(EMPTY_FORM);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  /** '가입하시겠습니까?' 확인 대상 (검증을 통과한 입력값) */
  const [confirmForm, setConfirmForm] = useState<SignupForm | null>(null);
  /** 주소 검색 팝업에서 고른 주소 (화면 표시용, 서버에는 roadAddrMgtNo 만 보낸다) */
  const [address, setAddress] = useState<Address | null>(null);
  const [addressOpen, setAddressOpen] = useState(false);
  const detailRef = useRef<HTMLInputElement>(null);
  /** 고른 사진 (없으면 기본 사진) */
  const [photo, setPhoto] = useState<File | null>(null);
  const photoPreview = useObjectUrl(photo);
  const [photoError, setPhotoError] = useState('');

  // 로그인한 채로 주소를 직접 열어도 가입 전에 로그인 세션을 없앤다.
  useEffect(() => {
    if (user) {
      void resetSession();
    }
  }, [user, resetSession]);

  const change = (field: Field, value: string) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    setFieldErrors((prev) => ({ ...prev, [field]: undefined }));
  };

  // 주소 검색 팝업에서 고르면 기본 주소를 채우고 상세 주소 칸으로 간다.
  const selectAddress = (selected: Address) => {
    setAddress(selected);
    change('roadAddrMgtNo', selected.roadAddrMgtNo);
    setAddressOpen(false);
    setTimeout(() => detailRef.current?.focus(), 0);
  };

  // 가입 완료 : 입력값을 검증하고 통과하면 확인 팝업을 띄운다.
  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const trimmed: SignupForm = {
      ...form,
      userId: form.userId.trim(),
      userName: form.userName.trim(),
      email: form.email.trim(),
      addressDetail: form.addressDetail.trim(),
    };
    const errors = validate(trimmed);
    setFieldErrors(errors);
    setError('');
    if (Object.keys(errors).length === 0) {
      setConfirmForm(trimmed);
    }
  };

  // 확인 팝업에서 '예' : 서버에 가입을 요청한다.
  const runSignup = async (trimmed: SignupForm) => {
    setConfirmForm(null);
    setSubmitting(true);
    setPhotoError('');
    try {
      await signup(trimmed, photo);
      const state: LoginRedirectState = {
        message: `회원 가입이 완료되었습니다. 가입한 아이디(${trimmed.userId})로 로그인해 주세요.`,
        userId: trimmed.userId,
      };
      navigate('/login', { replace: true, state });
    } catch (err) {
      // 입력값 오류(400)는 칸별로, 중복(409) 등은 폼 아래에 보여 준다.
      const serverErrors: FieldErrors = {};
      for (const fe of toFieldErrors(err)) {
        if (fe.field in EMPTY_FORM) {
          serverErrors[fe.field as Field] = fe.message;
        }
      }
      setFieldErrors(serverErrors);
      if (PHOTO_ERROR_CODES.includes(toErrorCode(err) ?? '')) {
        setPhotoError(toErrorMessage(err));
        setError('사진을 확인해 주세요.');
      } else {
        setError(Object.keys(serverErrors).length > 0 ? '입력값을 확인해 주세요.' : toErrorMessage(err));
      }
      setSubmitting(false);
    }
  };

  const fieldError = (field: Field) =>
    fieldErrors[field] && <span className="field-error">{fieldErrors[field]}</span>;

  return (
    <>
      <form className="login-form" onSubmit={handleSubmit} noValidate>
        <h1>회원 가입</h1>

        <div className="photo-field">
          <UserPhoto src={photoPreview} alt={photo ? '고른 사진 미리보기' : '기본 사진'} />
          <div className="photo-field-body">
            <span className="photo-field-title">사진 (선택)</span>
            <div className="photo-actions">
              <PhotoInput
                onSelect={(file) => {
                  setPhoto(file);
                  setPhotoError('');
                }}
                label={photo ? '다른 사진' : '사진 선택'}
              />
              {photo && (
                <button
                  type="button"
                  className="btn"
                  onClick={() => {
                    setPhoto(null);
                    setPhotoError('');
                  }}
                >
                  기본 사진으로
                </button>
              )}
            </div>
            <span className="field-help">
              {photo ? photo.name : 'PNG, JPG 파일 (최대 10MB). 올리지 않으면 기본 사진으로 가입합니다.'}
            </span>
            {photoError && <span className="field-error">{photoError}</span>}
          </div>
        </div>

        <label>
          아이디
          <input
            type="text"
            value={form.userId}
            onChange={(e) => change('userId', e.target.value.toLowerCase())}
            maxLength={20}
            autoComplete="username"
            autoFocus
          />
          <span className="field-help">영문 소문자로 시작, 영문 소문자·숫자·마침표(.)·밑줄(_) 4~20자</span>
          {fieldError('userId')}
        </label>
        <label>
          비밀번호
          <input
            type="password"
            value={form.password}
            onChange={(e) => change('password', e.target.value)}
            maxLength={100}
            autoComplete="new-password"
          />
          <span className="field-help">공백 없이 영문과 숫자를 포함해 8자 이상</span>
          {fieldError('password')}
        </label>
        <label>
          비밀번호 확인
          <input
            type="password"
            value={form.passwordConfirm}
            onChange={(e) => change('passwordConfirm', e.target.value)}
            maxLength={100}
            autoComplete="new-password"
          />
          {fieldError('passwordConfirm')}
        </label>
        <label>
          사용자 이름
          <input
            type="text"
            value={form.userName}
            onChange={(e) => change('userName', e.target.value)}
            maxLength={50}
            autoComplete="nickname"
          />
          <span className="field-help">게시글·댓글에 작성자로 표시됩니다. (2~50자)</span>
          {fieldError('userName')}
        </label>
        <label>
          이메일
          <input
            type="email"
            value={form.email}
            onChange={(e) => change('email', e.target.value)}
            maxLength={100}
            autoComplete="email"
          />
          {fieldError('email')}
        </label>
        <div className="address-field">
          <span className="address-field-title">주소</span>
          <div className="address-zipcode-row">
            <input
              type="text"
              value={address?.zipcode ?? ''}
              placeholder="우편번호"
              aria-label="우편번호"
              readOnly
              onClick={() => setAddressOpen(true)}
            />
            <button type="button" className="btn" onClick={() => setAddressOpen(true)}>
              주소 검색
            </button>
          </div>
          <input
            type="text"
            value={address ? `${address.roadAddr}${address.roadAddrRef ? ` ${address.roadAddrRef}` : ''}` : ''}
            placeholder="주소 검색 버튼을 눌러 주소를 선택해 주세요."
            aria-label="기본 주소"
            readOnly
            onClick={() => setAddressOpen(true)}
          />
          {fieldError('roadAddrMgtNo')}
          <input
            ref={detailRef}
            type="text"
            value={form.addressDetail}
            onChange={(e) => change('addressDetail', e.target.value)}
            maxLength={100}
            placeholder="상세 주소 (동·호수 등, 선택)"
            aria-label="상세 주소"
            autoComplete="address-line2"
            disabled={!address}
          />
          {fieldError('addressDetail')}
        </div>

        {error && (
          <p className="form-error" role="alert">
            {error}
          </p>
        )}

        <div className="login-actions">
          <button type="submit" className="btn primary login-submit" disabled={submitting}>
            {submitting ? '가입 처리 중…' : '가입 완료'}
          </button>
          <Link to="/login" className="btn login-signup">
            취소
          </Link>
        </div>

        {confirmForm && (
          <Modal title="회원 가입" onClose={() => setConfirmForm(null)}>
            <p>가입하시겠습니까?</p>
            <div className="modal-actions">
              <button type="button" className="btn" onClick={() => setConfirmForm(null)}>
                아니오
              </button>
              <button type="button" className="btn primary" onClick={() => void runSignup(confirmForm)} autoFocus>
                예
              </button>
            </div>
          </Modal>
        )}
      </form>

      {addressOpen && <AddressSearchModal onSelect={selectAddress} onClose={() => setAddressOpen(false)} />}
    </>
  );
}
