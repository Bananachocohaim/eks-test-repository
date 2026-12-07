import { Route, Routes } from 'react-router-dom'
import HelloPage from './pages/HelloPage'
import HomePage from './pages/HomePage'

function App() {
  return (
    <Routes>
      <Route path="/" element={<HomePage />} />
      <Route path="/hello" element={<HelloPage />} />
    </Routes>
  )
}

export default App
