import { Link } from 'react-router-dom'
import '../App.css'

function HelloPage() {
  return (
    <div className="page">
      <div className="card">
        <h1>/hello 페이지</h1>
        <p className="subtitle">React Router로 새로 추가된 두 번째 화면</p>

        <p className="message">
          이 페이지는 백엔드 API가 아니라, 순수하게 <code>react-router-dom</code>의{' '}
          <code>&lt;Route path="/hello"&gt;</code> 선언으로 뜬 화면입니다.
        </p>

        <Link className="nav-link" to="/">
          &larr; 홈으로 돌아가기
        </Link>
      </div>
    </div>
  )
}

export default HelloPage
