import {
  DeleteOutlined,
  FileTextOutlined,
  LogoutOutlined,
  MessageOutlined,
  PaperClipOutlined,
  PlusOutlined,
  ReloadOutlined,
  SendOutlined,
  ThunderboltOutlined
} from '@ant-design/icons';
import type { UploadProps } from 'antd';
import {
  Avatar,
  Button,
  Card,
  Col,
  Divider,
  Drawer,
  Flex,
  Input,
  Layout,
  List,
  Row,
  Space,
  Switch,
  Tag,
  Tooltip,
  Typography,
  Upload,
  message
} from 'antd';
import dayjs from 'dayjs';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { fetchChunks, fetchFileInfo, parseDocument, uploadFile, vectorizeFile, deleteFile } from '../api/files';
import { sendChatMessage } from '../api/chat';
import { useWebSocketChat } from '../hooks/useWebSocketChat';
import { useAuthStore } from '../store/auth';
import type { ChatMessage, ChunkItem, ConversationSession, FileItem } from '../types';

const { Header, Content } = Layout;
const { Title, Text, Paragraph } = Typography;
const { TextArea } = Input;

const createSession = (title?: string): ConversationSession => ({
  id: typeof crypto !== 'undefined' && crypto.randomUUID ? crypto.randomUUID() : `${Date.now()}`,
  title: title ?? '即时对话',
  createdAt: new Date().toISOString(),
  updatedAt: new Date().toISOString(),
  messages: []
});

const readStorage = <T,>(key: string, fallback: T): T => {
  if (typeof window === 'undefined') return fallback;
  try {
    const raw = window.localStorage.getItem(key);
    return raw ? (JSON.parse(raw) as T) : fallback;
  } catch {
    return fallback;
  }
};

const writeStorage = (key: string, value: unknown) => {
  if (typeof window === 'undefined') return;
  window.localStorage.setItem(key, JSON.stringify(value));
};

const Dashboard = () => {
  const [messageApi, contextHolder] = message.useMessage();
  const user = useAuthStore((state) => state.user);
  const logout = useAuthStore((state) => state.logout);

  const fileStorageKey = user ? `ragflow:files:${user.id}` : 'ragflow:files:guest';
  const sessionStorageKey = user ? `ragflow:sessions:${user.id}` : 'ragflow:sessions:guest';

  const [files, setFiles] = useState<FileItem[]>(() => readStorage<FileItem[]>(fileStorageKey, []));
  const [sessions, setSessions] = useState<ConversationSession[]>(() => {
    const stored = readStorage<ConversationSession[]>(sessionStorageKey, []);
    if (stored.length) return stored;
    return [createSession()];
  });
  const [currentSessionId, setCurrentSessionId] = useState<string>(() => {
    const stored = readStorage<ConversationSession[]>(sessionStorageKey, []);
    return stored[0]?.id ?? '';
  });

  useEffect(() => {
    const storedFiles = readStorage<FileItem[]>(fileStorageKey, []);
    setFiles(storedFiles);
  }, [fileStorageKey]);

  useEffect(() => {
    const storedSessions = readStorage<ConversationSession[]>(sessionStorageKey, []);
    if (storedSessions.length) {
      setSessions(storedSessions);
      setCurrentSessionId(storedSessions[0].id);
    } else {
      const seed = createSession();
      setSessions([seed]);
      setCurrentSessionId(seed.id);
    }
  }, [sessionStorageKey]);

  useEffect(() => {
    writeStorage(fileStorageKey, files);
  }, [files, fileStorageKey]);

  useEffect(() => {
    writeStorage(sessionStorageKey, sessions);
  }, [sessions, sessionStorageKey]);

  const currentSession = useMemo(
    () => sessions.find((session) => session.id === currentSessionId) ?? sessions[0],
    [sessions, currentSessionId]
  );

  const ensureSession = useCallback(() => {
    if (currentSession) return currentSession.id;
    const seed = createSession(`对话 ${sessions.length + 1}`);
    setSessions((prev) => [seed, ...prev]);
    setCurrentSessionId(seed.id);
    return seed.id;
  }, [currentSession, sessions.length]);

  const [orgTag, setOrgTag] = useState('');
  const [isPublic, setIsPublic] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [fileAction, setFileAction] = useState<{ id: string; type: 'parse' | 'vector' | 'delete' } | null>(null);
  const [chunkDrawerOpen, setChunkDrawerOpen] = useState(false);
  const [chunkFileName, setChunkFileName] = useState('');
  const [chunkData, setChunkData] = useState<ChunkItem[]>([]);

  const [chatInput, setChatInput] = useState('');
  const [chatLoading, setChatLoading] = useState(false);
  const { status: wsStatus, sendMessage: sendViaWs } = useWebSocketChat(user?.id);

  const handleUpload = async (file: File) => {
    setUploading(true);
    try {
      const response = await uploadFile({ file, orgTag: orgTag || undefined, isPublic });
      let record: FileItem = {
        fileMd5: response.fileMd5,
        fileName: response.fileName,
        fileSize: response.fileSize,
        orgTag,
        isPublic,
        updatedAt: new Date().toISOString()
      };

      try {
        const info = await fetchFileInfo(response.fileMd5);
        record = { ...record, ...info };
      } catch {
        // ignore, fallback to upload response
      }

      setFiles((prev) => {
        const next = [record, ...prev.filter((item) => item.fileMd5 !== record.fileMd5)];
        return next.slice(0, 20);
      });
      messageApi.success('文件上传成功');
    } catch (error: any) {
      const errMsg = error?.response?.data?.message ?? error?.message ?? '上传失败';
      messageApi.error(errMsg);
    } finally {
      setUploading(false);
    }
  };

  const uploadProps: UploadProps = {
    multiple: false,
    showUploadList: false,
    accept: '.pdf,.doc,.docx,.txt,.md,.ppt,.pptx',
    beforeUpload: (file) => {
      handleUpload(file as File);
      return false;
    }
  };

  const handleParse = async (file: FileItem) => {
    setFileAction({ id: file.fileMd5, type: 'parse' });
    try {
      const result = await parseDocument(file.fileMd5, { orgTag: file.orgTag ?? undefined, isPublic: file.isPublic });
      setFiles((prev) =>
        prev.map((item) => (item.fileMd5 === file.fileMd5 ? { ...item, chunkCount: result.chunkCount } : item))
      );
      messageApi.success('解析任务提交成功');
    } catch (error: any) {
      const errMsg = error?.response?.data?.message ?? '解析失败';
      messageApi.error(errMsg);
    } finally {
      setFileAction(null);
    }
  };

  const handleVectorize = async (file: FileItem) => {
    setFileAction({ id: file.fileMd5, type: 'vector' });
    try {
      await vectorizeFile(file.fileMd5, { orgTag: file.orgTag ?? undefined, isPublic: file.isPublic });
      messageApi.success('向量化任务已启动');
    } catch (error: any) {
      messageApi.error(error?.response?.data?.message ?? '向量化失败');
    } finally {
      setFileAction(null);
    }
  };

  const handleDelete = async (file: FileItem) => {
    setFileAction({ id: file.fileMd5, type: 'delete' });
    try {
      await deleteFile(file.fileMd5);
      setFiles((prev) => prev.filter((item) => item.fileMd5 !== file.fileMd5));
      messageApi.success('删除成功');
    } catch (error: any) {
      messageApi.error(error?.response?.data?.message ?? '删除失败');
    } finally {
      setFileAction(null);
    }
  };

  const handleViewChunks = async (file: FileItem) => {
    try {
      const chunks = await fetchChunks(file.fileMd5);
      setChunkData(chunks);
      setChunkFileName(file.fileName);
      setChunkDrawerOpen(true);
    } catch (error: any) {
      messageApi.error(error?.response?.data?.message ?? '获取文本块失败');
    }
  };

  const appendMessages = (sessionId: string, newMessages: ChatMessage[]) => {
    setSessions((prev) =>
      prev.map((session) =>
        session.id === sessionId
          ? {
              ...session,
              messages: [...session.messages, ...newMessages],
              updatedAt: new Date().toISOString()
            }
          : session
      )
    );
  };

  const updateMessage = (sessionId: string, messageId: string, updater: (msg: ChatMessage) => ChatMessage) => {
    setSessions((prev) =>
      prev.map((session) =>
        session.id === sessionId
          ? {
              ...session,
              messages: session.messages.map((msg) => (msg.id === messageId ? updater(msg) : msg)),
              updatedAt: new Date().toISOString()
            }
          : session
      )
    );
  };

  const handleSend = async () => {
    const content = chatInput.trim();
    if (!content) {
      messageApi.warning('请输入问题');
      return;
    }
    if (chatLoading) {
      messageApi.warning('上一条消息还在处理中');
      return;
    }
    const sessionId = ensureSession();
    const timestamp = new Date().toISOString();
    const userMessage: ChatMessage = {
      id: `user-${Date.now()}`,
      role: 'user',
      content,
      createdAt: timestamp
    };
    const assistantMessage: ChatMessage = {
      id: `assistant-${Date.now()}`,
      role: 'assistant',
      content: '',
      createdAt: timestamp,
      streaming: true
    };
    appendMessages(sessionId, [userMessage, assistantMessage]);
    setChatInput('');
    setChatLoading(true);

    const finalize = (text: string, success = true) => {
      updateMessage(sessionId, assistantMessage.id, (msg) => ({
        ...msg,
        content: text,
        streaming: false
      }));
      setChatLoading(false);
      if (!success) {
        messageApi.error(text);
      }
    };

    const sent = sendViaWs(content, {
      onChunk: (chunk) => {
        updateMessage(sessionId, assistantMessage.id, (msg) => ({
          ...msg,
          content: `${msg.content ?? ''}${chunk}`,
          streaming: true
        }));
      },
      onDone: () => {
        updateMessage(sessionId, assistantMessage.id, (msg) => ({
          ...msg,
          streaming: false
        }));
        setChatLoading(false);
      },
      onError: (msg) => {
        finalize(`❗ ${msg}`, false);
      }
    });

    if (!sent) {
      try {
        const { response } = await sendChatMessage(content);
        finalize(response);
      } catch (error: any) {
        const errMsg = error?.response?.data?.message ?? error?.message ?? '对话失败';
        finalize(`❗ ${errMsg}`, false);
      }
    }
  };

  const handleNewSession = () => {
    const session = createSession(`对话 ${sessions.length + 1}`);
    setSessions((prev) => [session, ...prev]);
    setCurrentSessionId(session.id);
  };

  const currentMessages = currentSession?.messages ?? [];

  return (
    <Layout className="app-shell">
      {contextHolder}
      <Header style={{ padding: '0 48px', background: 'transparent' }}>
        <Flex justify="space-between" align="center">
          <div>
            <Title level={3} style={{ marginBottom: 0 }}>
              Bao RagFlow 控制台
            </Title>
            <Text type="secondary">统一管理认证、文件、解析、向量化与 RAG 对话</Text>
          </div>
          <Space size="large">
            <Tag color={wsStatus === 'open' ? 'green' : wsStatus === 'connecting' ? 'blue' : 'red'}>
              {wsStatus === 'open' ? 'WebSocket 已连接' : wsStatus === 'connecting' ? '连接中' : '未连接'}
            </Tag>
            <Space>
              <Avatar size="large">{user?.username?.slice(0, 1).toUpperCase()}</Avatar>
              <div>
                <Text strong>{user?.username}</Text>
                <Paragraph style={{ margin: 0 }} type="secondary">
                  {user?.role}
                </Paragraph>
              </div>
            </Space>
            <Button icon={<LogoutOutlined />} onClick={logout}>
              退出
            </Button>
          </Space>
        </Flex>
      </Header>
      <Content style={{ padding: '24px 48px 48px' }}>
        <Row gutter={[24, 24]}>
          <Col xs={24} lg={9}>
            <Space direction="vertical" style={{ width: '100%' }} size={24}>
              <Card
                title="知识库文件"
                extra={<Tag color="purple">{files.length} 个文件</Tag>}
                styles={{ body: { paddingBottom: 0 } }}
              >
                <Space direction="vertical" style={{ width: '100%' }} size="middle">
                  <Flex gap={12} wrap>
                    <Input
                      placeholder="组织标签（可选）"
                      value={orgTag}
                      onChange={(e) => setOrgTag(e.target.value)}
                      prefix={<PaperClipOutlined />}
                    />
                    <Flex align="center" gap={8}>
                      <Switch checked={isPublic} onChange={setIsPublic} />
                      <Text type="secondary">公共知识</Text>
                    </Flex>
                  </Flex>
                  <Upload.Dragger {...uploadProps} disabled={uploading}>
                    <p className="ant-upload-drag-icon">
                      <FileTextOutlined />
                    </p>
                    <p className="ant-upload-text">点击或拖拽上传文件</p>
                    <p className="ant-upload-hint">支持 PDF、Word、PPT、TXT 等常用文档</p>
                  </Upload.Dragger>
                </Space>
                <Divider />
                <List
                  dataSource={files}
                  locale={{ emptyText: '暂未上传文件' }}
                  renderItem={(item) => (
                    <List.Item
                      key={item.fileMd5}
                      actions={[
                        <Tooltip title="解析文本" key="parse">
                          <Button
                            size="small"
                            type="text"
                            icon={<ReloadOutlined />}
                            loading={fileAction?.id === item.fileMd5 && fileAction.type === 'parse'}
                            onClick={() => handleParse(item)}
                          />
                        </Tooltip>,
                        <Tooltip title="向量化" key="vector">
                          <Button
                            size="small"
                            type="text"
                            icon={<ThunderboltOutlined />}
                            loading={fileAction?.id === item.fileMd5 && fileAction.type === 'vector'}
                            onClick={() => handleVectorize(item)}
                          />
                        </Tooltip>,
                        <Tooltip title="查看文本块" key="chunks">
                          <Button size="small" type="text" onClick={() => handleViewChunks(item)}>
                            块
                          </Button>
                        </Tooltip>,
                        <Tooltip title="删除文件" key="delete">
                          <Button
                            size="small"
                            type="text"
                            danger
                            icon={<DeleteOutlined />}
                            loading={fileAction?.id === item.fileMd5 && fileAction.type === 'delete'}
                            onClick={() => handleDelete(item)}
                          />
                        </Tooltip>
                      ]}
                    >
                      <List.Item.Meta
                        title={item.fileName}
                        description={
                          <Space>
                            <Text type="secondary">
                              {(((item.fileSize ?? 0) / 1024) || 0).toFixed(1)} KB
                            </Text>
                            {item.chunkCount ? <Tag color="cyan">{item.chunkCount} 块</Tag> : null}
                            {item.isPublic ? <Tag color="purple">Public</Tag> : <Tag>Private</Tag>}
                          </Space>
                        }
                      />
                    </List.Item>
                  )}
                />
              </Card>
            </Space>
          </Col>
          <Col xs={24} lg={15}>
            <Space direction="vertical" style={{ width: '100%' }} size={24}>
              <Card
                title={currentSession?.title ?? '即时对话'}
                extra={
                  <Space>
                    <Button icon={<PlusOutlined />} onClick={handleNewSession}>
                      新建对话
                    </Button>
                  </Space>
                }
              >
                <div className="chat-container">
                  <div className="chat-messages">
                    {currentMessages.length === 0 ? (
                      <Flex
                        align="center"
                        justify="center"
                        style={{ height: '100%', color: '#9ea0b3' }}
                        vertical
                      >
                        <MessageOutlined style={{ fontSize: 32 }} />
                        <Text>开始提问，系统会结合知识库智能回答</Text>
                      </Flex>
                    ) : (
                      currentMessages.map((msg) => (
                        <div
                          key={msg.id}
                          className={`message-item ${msg.role === 'user' ? 'message-item--user' : ''}`}
                        >
                          <Avatar
                            style={{ backgroundColor: msg.role === 'user' ? '#6c63ff' : '#edf0ff', color: '#fff' }}
                          >
                            {msg.role === 'user' ? user?.username?.slice(0, 1).toUpperCase() ?? 'U' : 'AI'}
                          </Avatar>
                          <div className={`message-bubble ${msg.role}`}>
                            {msg.content || (msg.streaming ? '生成中...' : '...')}
                          </div>
                        </div>
                      ))
                    )}
                  </div>
                  <Divider />
                  <Space style={{ width: '100%' }} direction="vertical">
                    <TextArea
                      autoSize={{ minRows: 2, maxRows: 4 }}
                      placeholder="请输入你的问题，Shift+Enter 换行"
                      value={chatInput}
                      onChange={(e) => setChatInput(e.target.value)}
                      onPressEnter={(e) => {
                        if (!e.shiftKey) {
                          e.preventDefault();
                          handleSend();
                        }
                      }}
                    />
                    <Flex justify="space-between" align="center">
                      <Text type="secondary">支持实时流式输出，自动携带历史上下文</Text>
                      <Button
                        type="primary"
                        icon={<SendOutlined />}
                        onClick={handleSend}
                        loading={chatLoading}
                      >
                        发送
                      </Button>
                    </Flex>
                  </Space>
                </div>
              </Card>
              <Card title="历史会话" extra={<Text type="secondary">本地保存，可继续追问</Text>}>
                <List
                  dataSource={sessions}
                  renderItem={(session) => (
                    <List.Item
                      key={session.id}
                      style={{
                        cursor: 'pointer',
                        background: session.id === currentSession?.id ? '#f4f5ff' : undefined,
                        borderRadius: 12,
                        marginBottom: 8,
                        padding: 12
                      }}
                      onClick={() => setCurrentSessionId(session.id)}
                    >
                      <List.Item.Meta
                        title={
                          <Space>
                            <Text strong>{session.title}</Text>
                            <Tag>{session.messages.length} 条</Tag>
                          </Space>
                        }
                        description={
                          <Text type="secondary">
                            {dayjs(session.updatedAt).format('MM-DD HH:mm')} ·{' '}
                            {session.messages[session.messages.length - 1]?.content.slice(0, 20) ?? '尚无内容'}
                          </Text>
                        }
                      />
                    </List.Item>
                  )}
                />
              </Card>
            </Space>
          </Col>
        </Row>
      </Content>
      <Drawer
        title={`文本块 - ${chunkFileName}`}
        open={chunkDrawerOpen}
        width={520}
        onClose={() => setChunkDrawerOpen(false)}
      >
        <List
          dataSource={chunkData}
          renderItem={(chunk) => (
            <List.Item key={chunk.chunkId}>
              <List.Item.Meta
                title={`#${chunk.chunkId + 1}`}
                description={<Paragraph style={{ marginBottom: 0 }}>{chunk.content}</Paragraph>}
              />
            </List.Item>
          )}
        />
      </Drawer>
    </Layout>
  );
};

export default Dashboard;

