import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import '../App.css'

interface HelloResponse {
  message: string
  javaVersion: string
  virtualThread: boolean
  threadInfo: string
  serverTime: string
}

function HomePage() {
  const [data, setData] = useState<HelloResponse | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    fetch('/api/hello')
      .then((res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`)
        return res.json() as Promise<HelloResponse>
      })
      .then(setData)
      .catch((err) => setError(String(err)))
  }, [])

  return (
    <div className="page">
      <div className="card">
        <h1>EKS Test App</h1>
        <p className="subtitle">Spring Boot 4.1 + Java 21 &rarr; React 19.3</p>

        {error && <p className="error">백엔드 연결 실패: {error}</p>}

        {!data && !error && <p className="loading">백엔드에서 데이터를 불러오는 중...</p>}

        {data && (
          <div className="info">
            <p className="message">{data.message}</p>
            <dl>
              <dt>Java 버전</dt>
              <dd>{data.javaVersion}</dd>

              <dt>가상 스레드(Virtual Thread) 사용 여부</dt>
              <dd className={data.virtualThread ? 'ok' : 'warn'}>
                {data.virtualThread ? '✅ true' : '❌ false'}
              </dd>

              <dt>처리 스레드 정보</dt>
              <dd className="mono">{data.threadInfo}</dd>

              <dt>서버 시각</dt>
              <dd>{data.serverTime}</dd>
            </dl>
          </div>
        )}

        <Link className="nav-link" to="/hello">
          /hello 페이지로 이동 &rarr;
        </Link>
      </div>
    </div>
  )
}

export default HomePage
