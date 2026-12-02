interface Props {
  email: string | null | undefined;
}

/**
 * 이메일 주소 표시. 화면에 이메일을 보여 줄 때는 예외 없이 이 컴포넌트를 써서 mailto: 링크로 만든다.
 * (누르면 메일 프로그램이 받는 사람을 채운 채 열린다) 이메일이 없으면 '-' 를 보여 준다.
 */
export default function EmailLink({ email }: Props) {
  if (!email) {
    return <>-</>;
  }
  return (
    <a href={`mailto:${email}`} className="email-link" title={`${email} 로 메일 보내기`}>
      {email}
    </a>
  );
}
