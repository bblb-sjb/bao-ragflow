import { Flex } from 'antd';
import AuthView from './pages/AuthView';
import Dashboard from './pages/Dashboard';
import { useAuthStore } from './store/auth';
import './App.css';

function App() {
  const token = useAuthStore((state) => state.token);
  const initializing = useAuthStore((state) => state.initializing);

  if (initializing) {
    return (
      <Flex align="center" justify="center" style={{ minHeight: '100vh' }}>
        正在加载...
      </Flex>
    );
  }

  return token ? <Dashboard /> : <AuthView />;
}

export default App;
