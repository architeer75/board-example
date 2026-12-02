import { useState } from 'react';
import type { FormEvent } from 'react';
import { toErrorMessage } from '../api/client';
import { searchAddresses } from '../api/zipcodeApi';
import type { Address, Paging } from '../types/board';
import Modal from './Modal';
import Pagination from './Pagination';

interface Props {
  onSelect: (address: Address) => void;
  onClose: () => void;
}

const PAGE_SIZE = 10;

/**
 * 도로명주소 검색 팝업
 *  - 도로명 + 건물번호(세종대로 209) 또는 동·리 + 지번(세종로 77-6)으로 찾고, 목록에서 하나를 고른다.
 *  - 고르면 onSelect 로 넘기고 닫는다. 상세 주소는 호출한 화면에서 입력한다.
 */
export default function AddressSearchModal({ onSelect, onClose }: Props) {
  const [keyword, setKeyword] = useState('');
  /** 마지막으로 검색한 검색어 (페이지를 넘길 때 쓴다) */
  const [searched, setSearched] = useState('');
  const [result, setResult] = useState<Paging<Address> | null>(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const search = async (text: string, page: number) => {
    setLoading(true);
    setError('');
    try {
      setResult(await searchAddresses(text, page, PAGE_SIZE));
      setSearched(text);
    } catch (err) {
      setResult(null);
      setError(toErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const text = keyword.trim();
    if (text.length < 2) {
      setError('도로명 + 건물번호 또는 동·리 + 지번을 입력해 주세요.');
      return;
    }
    void search(text, 1);
  };

  return (
    <Modal title="도로명주소 검색" onClose={onClose}>
      <form className="address-search" onSubmit={handleSubmit}>
        <input
          type="search"
          value={keyword}
          onChange={(e) => setKeyword(e.target.value)}
          maxLength={50}
          placeholder="예: 세종대로 209, 세종로 77-6"
          aria-label="주소 검색어"
          autoFocus
        />
        <button type="submit" className="btn primary" disabled={loading}>
          검색
        </button>
      </form>
      <ul className="address-tips muted">
        <li>도로명 + 건물번호 : 세종대로 209, 테헤란로 138</li>
        <li>동·리 + 지번 : 세종로 77-6, 청운동 산 1-1</li>
        <li>시도·시군구를 앞에 붙이면 더 좁혀집니다. (예: 종로구 세종대로 209)</li>
      </ul>

      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      {loading && <p className="muted">검색 중입니다…</p>}

      {result && !loading && (
        <>
          <p className="address-count" aria-live="polite">
            검색 결과 <strong>{result.totalCount.toLocaleString()}</strong>건
            {result.totalCount > 100 && ' (건물번호나 지번까지 입력하면 더 정확합니다)'}
          </p>
          {result.totalCount === 0 ? (
            <p className="muted">검색 결과가 없습니다. 도로명과 건물번호(또는 동과 지번)를 확인해 주세요.</p>
          ) : (
            <ul className="address-list">
              {result.content.map((address) => (
                <li key={address.roadAddrMgtNo}>
                  <button type="button" onClick={() => onSelect(address)}>
                    <span className="address-zipcode">{address.zipcode}</span>
                    <span className="address-road">
                      <span className="address-label">도로명</span>
                      {address.roadAddr} {address.roadAddrRef}
                    </span>
                    <span className="address-jibun">
                      <span className="address-label">지번</span>
                      {address.jibunAddr}
                    </span>
                  </button>
                </li>
              ))}
            </ul>
          )}
          <Pagination page={result.page} totalPages={result.totalPages} onChange={(p) => void search(searched, p)} />
        </>
      )}

      <div className="modal-actions">
        <button type="button" className="btn" onClick={onClose}>
          닫기
        </button>
      </div>
    </Modal>
  );
}
