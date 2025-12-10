import { LockOutlined, UserOutlined } from '@ant-design/icons';
import { Button, Form, Input, Space, Tabs, Typography, message } from 'antd';
import { useState } from 'react';
import { useAuthStore } from '../store/auth';
import type { AuthPayload } from '../types';

const { Title, Paragraph, Text } = Typography;

const AuthView = () => {
  const [messageApi, contextHolder] = message.useMessage();
  const [activeKey, setActiveKey] = useState<'login' | 'register'>('login');
  const login = useAuthStore((state) => state.login);
  const register = useAuthStore((state) => state.register);
  const loading = useAuthStore((state) => state.loading);

  const handleSubmit = async (values: AuthPayload) => {
    try {
      if (activeKey === 'login') {
        await login(values);
        messageApi.success('登录成功，欢迎回来');
      } else {
        await register(values);
        messageApi.success('注册并自动登录成功');
      }
    } catch (error: any) {
      const errMsg = error?.response?.data?.message ?? error?.message ?? '请求失败';
      messageApi.error(errMsg);
    }
  };

  return (
    <div className="auth-wrapper">
      {contextHolder}
      <div className="glass-card">
        <Space direction="vertical" size={24} style={{ width: '100%' }}>
          <div>
            <Text type="secondary">Bao RagFlow</Text>
            <Title level={2} style={{ marginTop: 8 }}>
              一站式 RAG 控制台
            </Title>
            <Paragraph type="secondary" style={{ marginBottom: 0 }}>
              登录即可管理知识库、上传文件、实时对话以及查看历史记录。
            </Paragraph>
          </div>
          <Tabs
            activeKey={activeKey}
            onChange={(key) => setActiveKey(key as 'login' | 'register')}
            items={[
              { key: 'login', label: '登录账号' },
              { key: 'register', label: '注册新用户' }
            ]}
          />
          <Form layout="vertical" onFinish={handleSubmit}>
            <Form.Item
              name="username"
              label="用户名"
              rules={[{ required: true, message: '请输入用户名' }]}
            >
              <Input
                size="large"
                prefix={<UserOutlined />}
                placeholder="请输入账号"
                autoComplete="username"
              />
            </Form.Item>
            <Form.Item
              name="password"
              label="密码"
              rules={[{ required: true, message: '请输入密码' }]}
            >
              <Input.Password
                size="large"
                prefix={<LockOutlined />}
                placeholder="请输入密码"
                autoComplete={activeKey === 'login' ? 'current-password' : 'new-password'}
              />
            </Form.Item>
            <Button type="primary" htmlType="submit" size="large" block loading={loading}>
              {activeKey === 'login' ? '登录' : '注册并登录'}
            </Button>
          </Form>
        </Space>
      </div>
    </div>
  );
};

export default AuthView;

