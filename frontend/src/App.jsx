import { useEffect, useRef, useState } from 'react'

function Icon({ name, size = 18 }) {
  const paths = {
    sparkle: <><path d="m12 3 1.9 5.8L20 11l-6.1 2.2L12 19l-2-5.8L4 11l6-2.2L12 3Z" /><path d="m19 14 .9 2.1L22 17l-2.1.9L19 20l-.9-2.1L16 17l2.1-.9L19 14Z" /></>,
    send: <><path d="m21 3-7.2 18-3.5-7.3L3 10.2 21 3Z" /><path d="M10.3 13.7 15 9" /></>,
    plus: <><path d="M12 5v14" /><path d="M5 12h14" /></>,
    arrow: <><path d="M5 12h14" /><path d="m13 6 6 6-6 6" /></>,
    calculator: <><rect x="5" y="3" width="14" height="18" rx="3" /><path d="M8 7h8v3H8zM8 14h.01M12 14h.01M16 14h.01M8 17h.01M12 17h.01M16 17h.01" /></>,
    check: <path d="m5 12 4 4L19 6" />,
    bot: <><rect x="4" y="7" width="16" height="13" rx="4" /><path d="M12 3v4M9 13h.01M15 13h.01M9 17h6" /><path d="M2 12v3M22 12v3" /></>,
  }
  return <svg aria-hidden="true" width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round">{paths[name]}</svg>
}

function timeLabel() {
  return new Intl.DateTimeFormat('zh-CN', { hour: '2-digit', minute: '2-digit' }).format(new Date())
}

const openingMessage = '你好！我可以调用 Java 加法工具。试着问我「请用工具计算 23 + 19」。'
const examples = ['用加法工具算 23 + 19', '计算 128 + 64', '帮我算一下 2026 + 11']

export default function App() {
  const [messages, setMessages] = useState([{ id: 'welcome', role: 'assistant', text: openingMessage, time: '' }])
  const [draft, setDraft] = useState('')
  const [isSending, setIsSending] = useState(false)
  const [error, setError] = useState('')
  const endRef = useRef(null)
  const hasConversation = messages.some((message) => message.role === 'user')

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
      setMessages((current) => [...current, {
        id: crypto.randomUUID(),
        role: 'assistant',
        text: (data.answer || '暂时没有收到回答。').replace(/\*\*(.*?)\*\*/g, '$1'),
        time: timeLabel(),
      }])
    } catch (requestError) {
      setError(requestError.message || '连接服务失败，请确认后端已启动。')
    } finally {
      setIsSending(false)
    }
  }

  function startNewChat() {
    setMessages([{ id: crypto.randomUUID(), role: 'assistant', text: openingMessage, time: '' }])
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
        <a className="brand" href="#top" aria-label="AgentPractice 首页">
          <span className="brand-mark"><Icon name="sparkle" size={20} /></span>
          <span className="brand-copy"><strong>AgentPractice</strong><small>TOOLS PLAYGROUND</small></span>
        </a>
        <div className="topbar-right">
          <span className="model-status model-label">DeepSeek Flash</span>
          <button className="new-chat-button" onClick={startNewChat} type="button"><Icon name="plus" size={16} /><span>新对话</span></button>
        </div>
      </header>

      <main className="workspace" id="top">
        <section className="intro-panel">
          <div className="eyebrow"><Icon name="sparkle" size={15} /> LANGCHAIN4J · TOOL CALLING</div>
          <h1>让 Agent<br /><span>动手计算。</span></h1>
          <p className="intro-copy">用自然语言提问，观察模型如何选择工具，再把结果整理成回答。</p>
          <div className="flow-card">
            <div className="flow-title">一次工具调用，三步完成</div>
            <div className="flow-steps">
              <div className="flow-step"><span className="step-number">01</span><strong>提出问题</strong><small>自然语言输入</small></div>
              <span className="flow-arrow"><Icon name="arrow" size={16} /></span>
              <div className="flow-step"><span className="step-number">02</span><strong>选择工具</strong><small>模型发起调用</small></div>
              <span className="flow-arrow"><Icon name="arrow" size={16} /></span>
              <div className="flow-step"><span className="step-number">03</span><strong>得到答案</strong><small>Java 返回结果</small></div>
            </div>
          </div>
          <div className="tool-note"><span className="tool-icon"><Icon name="calculator" size={18} /></span><span><strong>当前可用工具</strong><small>CalculatorTools · add</small></span><span className="tool-live"><i />已配置</span></div>
          <div className="privacy-note"><span className="privacy-dot" />本地学习环境 · 请求通过 Vite 转发至 Spring Boot</div>
        </section>

        <section className="chat-card" aria-label="Agent 对话">
          <div className="chat-header">
            <div className="agent-avatar"><Icon name="bot" size={20} /></div>
            <div className="chat-heading"><strong>Agent 助手</strong><span><i />准备就绪</span></div>
            <div className="chat-header-right"><span className="tool-tag"><Icon name="calculator" size={13} />加法工具</span><button className="mobile-new-chat" onClick={startNewChat} type="button" aria-label="新对话"><Icon name="plus" size={17} /></button></div>
          </div>
          <div className="message-list" aria-live="polite">
            {messages.map((message) => (
              <div className={`message-row ${message.role}`} key={message.id}>
                {message.role === 'assistant' && <div className="message-avatar"><Icon name="sparkle" size={14} /></div>}
                <div className="message-content">
                  <div className={`message-bubble ${message.role}`}>{message.text}</div>
                  {message.time && <span className="message-time">{message.time}</span>}
                </div>
              </div>
            ))}
            {isSending && <div className="message-row assistant"><div className="message-avatar"><Icon name="sparkle" size={14} /></div><div className="message-content"><div className="message-bubble assistant typing"><span /><span /><span /></div><span className="message-time">正在调用模型与工具</span></div></div>}
            <div ref={endRef} />
          </div>
          {!hasConversation && <div className="suggestions"><span className="suggestion-label">试试这样问</span><div className="suggestion-list">{examples.map((example) => <button key={example} onClick={() => sendMessage(example)} disabled={isSending} type="button">{example}<Icon name="arrow" size={14} /></button>)}</div></div>}
          <form className="composer-wrap" onSubmit={(event) => { event.preventDefault(); sendMessage() }}>
            {error && <div className="error-banner" role="alert">{error}</div>}
            <div className="composer">
              <textarea aria-label="输入消息" placeholder="问点什么，或让工具帮你计算…" rows="1" value={draft} onChange={(event) => setDraft(event.target.value)} onKeyDown={handleKeyDown} disabled={isSending} />
              <button className="send-button" type="submit" aria-label="发送消息" disabled={isSending || !draft.trim()}><Icon name="send" size={18} /></button>
            </div>
            <div className="composer-hint"><span>Enter 发送 <b>·</b> Shift + Enter 换行</span><span>由 AI 生成的回答可能有误</span></div>
          </form>
        </section>
      </main>
      <footer className="page-footer"><span>AGENTPRACTICE</span><span>一个用来理解工具调用的小小实验</span></footer>
    </div>
  )
}