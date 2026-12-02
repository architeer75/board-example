import { useEffect, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { toErrorCode, toErrorMessage, toFieldErrors } from '../api/client';
import { changeMyPhoto, fetchUser, resetMyPhoto, updateMyInfo } from '../api/userApi';
import { useAuth } from '../auth/AuthContext';
import AddressSearchModal from '../components/AddressSearchModal';
import Modal from '../components/Modal';
import UserPhotoEditor from '../components/UserPhotoEditor';
import type { Address, MyInfoForm, UserInfo } from '../types/board';
import { userPhotoUrl } from '../utils/photo';

type Field = keyof MyInfoForm;
type FieldErrors = Partial<Record<Field, string>>;

/** 서버 검증 오류(errors[].field) 중 이 화면의 칸 */
const FORM_FIELDS: Field[] = ['email', 'roadAddrMgtNo', 'addressDetail', 'currentPassword', 'password', 'passwordConfirm'];

/** 서버 UserSignupVo / MyInfoUpdateVo 와 같은 규칙 (최종 검증은 서버) */
const PASSWORD_PATTERN = /^(?=.*[A-Za-z])(?=.*[0-9])\S{8,100}$/;
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/** 칸을 가리키는 서버 오류 코드는 그 칸 아래에 보여 준다. */
const ERROR_CODE_FIELDS: Record<string, Field> = {
  EMAIL_DUPLICATED: 'email',
  ADDRESS_NOT_FOUND: 'roadAddrMgtNo',
  CURRENT_PASSWORD_MISMATCH: 'currentPassword',
  PASSWORD_CONFIRM_MISMATCH: 'passwordConfirm',
};

const toForm = (info: UserInfo): MyInfoForm => ({
  email: info.email ?? '',
  roadAddrMgtNo: '',
  addressDetail: info.addressDetail ?? '',
  currentPassword: '',
  password: '',
  passwordConfirm: '',
});

/** hasAddress : 저장된 주소가 있거나 새 주소를 골랐는지 */
function validate(form: MyInfoForm, hasAddress: boolean): FieldErrors {
  const errors: FieldErrors = {};
  if (!form.email) {
    errors.email = '이메일을 입력해 주세요.';
  } else if (!EMAIL_PATTERN.test(form.email) || form.email.length > 100) {
    errors.email = '이메일 형식이 올바르지 않습니다.';
  }
  if (!hasAddress) {
    errors.roadAddrMgtNo = '주소 검색으로 주소를 선택해 주세요.';
  }
  if (form.addressDetail.length > 100) {
    errors.addressDetail = '100자 이하로 입력해 주세요.';
  }
  // 새 비밀번호를 비우면 비밀번호는 바꾸지 않으므로 아래 칸들은 검사하지 않는다.
  if (form.password) {
    if (!PASSWORD_PATTERN.test(form.password)) {
      errors.password = '공백 없이 영문과 숫자를 포함해 8~100자로 입력해 주세요.';
    }
    if (form.passwordConfirm !== form.password) {
      errors.passwordConfirm = '새 비밀번호가 일치하지 않습니다.';
    }
    if (!form.currentPassword) {
      errors.currentPassword = '비밀번호를 바꾸려면 현재 비밀번호를 입력해 주세요.';
    }
  } else if (form.passwordConfirm) {
    errors.password = '새 비밀번호를 입력해 주세요.';
  }
  return errors;
}

/**
 * 개인정보 수정 화면 (머리글의 'OOO님 (아이디)' 링크)
 * - 로그인한 본인의 사진, 이메일, 주소, 비밀번호를 바꾼다. 아이디·사용자 이름은 바꿀 수 없다.
 * - 사진은 고르면 미리 보여 주고, 아래 '저장' 을 누를 때 다른 칸과 함께 올린다. (PUT /me/photo 후 PUT /me)
 *   '기본 사진으로' 는 확인을 받은 뒤 바로 되돌린다. (DELETE /me/photo)
 * - 주소는 주소 검색으로 새로 고른 경우에만 바꾸고, 고르지 않으면 상세 주소만 바꾼다.
 * - 새 비밀번호를 비우면 비밀번호는 그대로다. 바꾸면 서버가 모든 자동 로그인을 끊는다. (지금 로그인은 유지)
 */
export default function MyInfoPage() {
  const { user, setUser } = useAuth();
  const navigate = useNavigate();
  const [info, setInfo] = useState<UserInfo | null>(null);
  const [form, setForm] = useState<MyInfoForm | null>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [submitting, setSubmitting] = useState(false);
  /** '수정하시겠습니까?' 확인 대상 (검증을 통과한 입력값) */
  const [confirmForm, setConfirmForm] = useState<MyInfoForm | null>(null);
  /** 주소 검색 팝업에서 새로 고른 주소 (없으면 저장된 주소를 보여 준다) */
  const [newAddress, setNewAddress] = useState<Address | null>(null);
  const [addressOpen, setAddressOpen] = useState(false);
  const detailRef = useRef<HTMLInputElement>(null);
  /** 이 화면에서 사진을 바꾼 횟수 (사진 주소에 붙여 바뀐 사진을 바로 받게 한다) */
  const [photoChanges, setPhotoChanges] = useState(0);
  /** 고르고 아직 올리지 않은 사진 (아래 '저장' 에서 올린다) */
  const [photoFile, setPhotoFile] = useState<File | null>(null);

  const userId = user?.userId;

  // 사진을 바꾸면 사진 버전만 새 값으로 바꾼다. (입력 중인 다른 칸은 그대로 둔다)
  const applyPhoto = (updated: UserInfo) => {
    setInfo((prev) => (prev ? { ...prev, photoVersion: updated.photoVersion } : updated));
    setPhotoChanges((n) => n + 1);
  };

  useEffect(() => {
    if (!userId) {
      return;
    }
    let cancelled = false;
    fetchUser(userId)
      .then((data) => {
        if (!cancelled) {
          setInfo(data);
          setForm(toForm(data));
        }
      })
      .catch((e: unknown) => {
        if (!cancelled) {
          setError(toErrorMessage(e));
        }
      });
    return () => {
      cancelled = true;
    };
  }, [userId]);

  const change = (field: Field, value: string) => {
    setForm((prev) => (prev ? { ...prev, [field]: value } : prev));
    setFieldErrors((prev) => ({ ...prev, [field]: undefined }));
    setNotice('');
  };

  // 주소 검색 팝업에서 고르면 새 주소로 바꾸고 상세 주소를 비운 뒤 그 칸으로 간다.
  const selectAddress = (selected: Address) => {
    setNewAddress(selected);
    change('roadAddrMgtNo', selected.roadAddrMgtNo);
    change('addressDetail', '');
    setAddressOpen(false);
    setTimeout(() => detailRef.current?.focus(), 0);
  };

  // 저장 : 입력값을 검증하고 통과하면 확인 팝업을 띄운다.
  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!form || !info) {
      return;
    }
    const trimmed: MyInfoForm = { ...form, email: form.email.trim(), addressDetail: form.addressDetail.trim() };
    const errors = validate(trimmed, !!newAddress || !!info.address);
    setFieldErrors(errors);
    setError('');
    setNotice('');
    if (Object.keys(errors).length === 0) {
      setConfirmForm(trimmed);
    }
  };

  // 확인 팝업에서 '예' : 서버에 수정을 요청한다.
  const runUpdate = async (trimmed: MyInfoForm) => {
    setConfirmForm(null);
    setSubmitting(true);
    const photoSaved = !!photoFile;
    try {
      /*
       * 사진을 먼저 올린다. 사진이 형식·크기 오류면 다른 칸도 저장하지 않고 멈춘다.
       * (사진은 올라가고 다른 칸이 실패하면 사진만 바뀐 채 오류가 보인다. 다시 '저장' 하면 다른 칸만 보낸다)
       */
      if (photoFile) {
        applyPhoto(await changeMyPhoto(photoFile));
        setPhotoFile(null);
      }
      const updated = await updateMyInfo(trimmed);
      setInfo(updated);
      setForm(toForm(updated));
      setNewAddress(null);
      setFieldErrors({});
      if (user) {
        setUser({ ...user, email: updated.email });
      }
      const saved = photoSaved ? '사진과 개인정보가 수정되었습니다.' : '개인정보가 수정되었습니다.';
      setNotice(
        trimmed.password ? `${saved} 비밀번호가 바뀌어 다른 기기의 로그인 상태 유지가 해제되었습니다.` : saved,
      );
    } catch (err) {
      // 입력값 오류(400 INVALID_INPUT)는 칸별로, 칸을 가리키는 업무 오류는 그 칸에, 나머지는 폼 아래에 보여 준다.
      const serverErrors: FieldErrors = {};
      for (const fe of toFieldErrors(err)) {
        if ((FORM_FIELDS as string[]).includes(fe.field)) {
          serverErrors[fe.field as Field] = fe.message;
        }
      }
      const codeField = ERROR_CODE_FIELDS[toErrorCode(err) ?? ''];
      if (codeField) {
        serverErrors[codeField] = toErrorMessage(err);
      }
      setFieldErrors(serverErrors);
      setError(Object.keys(serverErrors).length > 0 ? '입력값을 확인해 주세요.' : toErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const fieldError = (field: Field) =>
    fieldErrors[field] && <span className="field-error">{fieldErrors[field]}</span>;

  // 새로 고른 주소가 있으면 그것을, 없으면 저장된 주소를 보여 준다.
  const shownZipcode = newAddress ? newAddress.zipcode : (info?.zipcode ?? '');
  const shownAddress = newAddress
    ? `${newAddress.roadAddr}${newAddress.roadAddrRef ? ` ${newAddress.roadAddrRef}` : ''}`
    : (info?.address ?? '');

  return (
    <>
      <form className="login-form my-info-form" onSubmit={handleSubmit} noValidate>
        <h1>개인정보 수정</h1>

        {!error && !form && <p className="muted">회원 정보를 불러오는 중입니다.</p>}

        {info && form && (
          <>
            <dl className="user-info my-info-fixed">
              <dt>아이디</dt>
              <dd>{info.userId}</dd>
              <dt>사용자 이름</dt>
              <dd>{info.userName}</dd>
            </dl>

            <div className="photo-field-wrap">
              <span className="photo-field-title">사진</span>
              <UserPhotoEditor
                src={userPhotoUrl(info.userId, info.photoVersion, photoChanges)}
                alt={`${info.userName} 사진`}
                onReset={async () => applyPhoto(await resetMyPhoto())}
                pendingFile={photoFile}
                onPendingFileChange={(file) => {
                  setPhotoFile(file);
                  setNotice('');
                }}
              />
            </div>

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
                  value={shownZipcode}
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
                value={shownAddress}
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
                disabled={!shownAddress}
              />
              {fieldError('addressDetail')}
            </div>

            <fieldset className="my-info-password">
              <legend>비밀번호 변경</legend>
              <p className="field-help">바꾸지 않으려면 비워 두세요.</p>
              <label>
                현재 비밀번호
                <input
                  type="password"
                  value={form.currentPassword}
                  onChange={(e) => change('currentPassword', e.target.value)}
                  maxLength={100}
                  autoComplete="current-password"
                />
                {fieldError('currentPassword')}
              </label>
              <label>
                새 비밀번호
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
                새 비밀번호 확인
                <input
                  type="password"
                  value={form.passwordConfirm}
                  onChange={(e) => change('passwordConfirm', e.target.value)}
                  maxLength={100}
                  autoComplete="new-password"
                />
                {fieldError('passwordConfirm')}
              </label>
            </fieldset>
          </>
        )}

        {notice && (
          <p className="login-notice" role="status">
            {notice}
          </p>
        )}
        {error && (
          <p className="form-error" role="alert">
            {error}
          </p>
        )}

        <div className="login-actions">
          <button type="submit" className="btn primary login-submit" disabled={!form || submitting}>
            {submitting ? '저장 중…' : '저장'}
          </button>
          <button type="button" className="btn login-signup" onClick={() => navigate(-1)}>
            이전 화면
          </button>
        </div>

        {confirmForm && (
          <Modal title="개인정보 수정" onClose={() => setConfirmForm(null)}>
            <p>수정하시겠습니까?</p>
            <div className="modal-actions">
              <button type="button" className="btn" onClick={() => setConfirmForm(null)}>
                아니오
              </button>
              <button type="button" className="btn primary" onClick={() => void runUpdate(confirmForm)} autoFocus>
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
