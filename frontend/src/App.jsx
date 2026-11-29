import { useEffect, useRef, useState } from 'react'

function Icon({ name, size = 18 }) {
  const paths = {
    plus: <><path d="M12 5v14" /><path d="M5 12h14" /></>,
    send: <><path d="m21 3-7.2 18-3.5-7.3L3 10.2 21 3Z" /><path d="M10.3 13.7 15 9" /></>,
  }
  return <svg aria-hidden="true" width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">{paths[name]}</svg>
}

function timeLabel() {
  return new Intl.DateTimeFormat('zh-CN', { hour: '2-digit', minute: '2-digit' }).format(new Date())
}

export default function App() {
  const [messages, setMessages] = useState([])
  const [draft, setDraft] = useState('')
  const [isSending, setIsSending] = useState(false)
  const [error, setError] = useState('')
  const endRef = useRef(null)

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [messages, isSending])

  async function sendMessage(value = draft) {
    const message = value.trim()
    if (!message || isSending) return
    setError('')
    setDraft('')
    setMessages((current) => [...current, { id: crypto.randomUUID(), role: 'user', text: message, time: timeLabel() }])
    setIsSending(true)
    try {
      const response = await fetch('/api/v1/tools/chat', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ message }),
      })
      const data = await response.json().catch(() => ({}))
      if (!response.ok) throw new Error(data.message || `请求失败（${response.status}）`)
      setMessages((current) => [...current, { id: crypto.randomUUID(), role: 'assistant', text: (data.answer || '暂时没有收到回答。').replace(/\*\*(.*?)\*\*/g, '$1'), time: timeLabel() }])
    } catch (requestError) {
      setError(requestError.message || '连接服务失败，请确认后端已启动。')
    } finally {
      setIsSending(false)
    }
  }

  function startNewChat() {
    setMessages([])
    setDraft('')
    setError('')
  }

  function handleKeyDown(event) {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault()
      sendMessage()
    }
  }

  return (
    <div className="app-shell">
      <header className="topbar">
        <a className="brand" href="#top">AgentPractice</a>
        <button className="new-chat-button" onClick={startNewChat} type="button"><Icon name="plus" size={16} /><span>新对话</span></button>
      </header>
      <main className="workspace" id="top">
        {messages.length === 0 ? (
          <section className="empty-state">
            <h1>有什么可以帮忙？</h1>
            <button className="prompt-chip" onClick={() => sendMessage('请用加法工具计算 23 + 19')} type="button">用工具计算 23 + 19 <span>↗</span></button>
          </section>
        ) : (
          <section className="message-list" aria-live="polite">
            {messages.map((message) => (
              <article className={`message-row ${message.role}`} key={message.id}>
                <div className={`message-bubble ${message.role}`}>{message.text}</div>
                {message.time && <time className="message-time">{message.time}</time>}
              </article>
            ))}
            {isSending && <article className="message-row assistant"><div className="message-bubble assistant typing"><span /><span /><span /></div></article>}
            <div ref={endRef} />
          </section>
        )}
        <form className="composer-wrap" onSubmit={(event) => { event.preventDefault(); sendMessage() }}>
          {error && <div className="error-banner" role="alert">{error}</div>}
          <div className="composer">
            <textarea aria-label="输入消息" placeholder="发送消息" rows="1" value={draft} onChange={(event) => setDraft(event.target.value)} onKeyDown={handleKeyDown} disabled={isSending} />
            <button className="send-button" type="submit" aria-label="发送消息" disabled={isSending || !draft.trim()}><Icon name="send" size={18} /></button>
          </div>
          <div className="composer-hint">Enter 发送 · Shift + Enter 换行</div>
        </form>
      </main>
    </div>
  )
}
