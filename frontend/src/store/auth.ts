import { create } from 'zustand';
import type { StoreApi } from 'zustand';
import { createJSONStorage, persist } from 'zustand/middleware';
import type { AuthPayload, UserInfo } from '../types';
import type { AuthResponseData } from '../api/auth';
import { login as loginApi, register as registerApi } from '../api/auth';
import { setAuthToken } from '../utils/token';

const isBrowser = typeof window !== 'undefined';
const noopStorage: Storage = {
  getItem: () => null,
  setItem: () => undefined,
  removeItem: () => undefined,
  clear: () => undefined,
  key: () => null,
  length: 0
};

interface AuthState {
  user: UserInfo | null;
  token: string;
  loading: boolean;
  initializing: boolean;
  login: (payload: AuthPayload) => Promise<AuthResponseData>;
  register: (payload: AuthPayload) => Promise<AuthResponseData>;
  logout: () => void;
}

let setStoreState: StoreApi<AuthState>['setState'] | null = null;

export const useAuthStore = create<AuthState>()(
  persist(
    (set) => {
      setStoreState = set;
      return {
        user: null,
        token: '',
        loading: false,
        initializing: isBrowser,
        login: async (payload: AuthPayload) => {
          set({ loading: true });
          try {
            const data = await loginApi(payload);
            setAuthToken(data.token);
            set({ user: data.user, token: data.token, loading: false, initializing: false });
            return data;
          } catch (error) {
            set({ loading: false });
            throw error;
          }
        },
        register: async (payload: AuthPayload) => {
          set({ loading: true });
          try {
            const data = await registerApi(payload);
            setAuthToken(data.token);
            set({ user: data.user, token: data.token, loading: false, initializing: false });
            return data;
          } catch (error) {
            set({ loading: false });
            throw error;
          }
        },
        logout: () => {
          setAuthToken('');
          set({ user: null, token: '', initializing: false });
        }
      };
    },
    {
      name: 'ragflow-auth',
      storage: createJSONStorage(() => (isBrowser ? localStorage : noopStorage)),
      onRehydrateStorage: () => (state, error) => {
        if (error) {
          console.error('Auth store rehydrate failed', error);
        }
        setAuthToken(state?.token ?? '');
        setStoreState?.({ initializing: false, token: state?.token ?? '', user: state?.user ?? null });
      }
    }
  )
);

setAuthToken(useAuthStore.getState().token);

let latestToken = useAuthStore.getState().token;
useAuthStore.subscribe((state) => {
  if (state.token !== latestToken) {
    latestToken = state.token;
    setAuthToken(latestToken);
  }
});

if (!isBrowser) {
  useAuthStore.setState({ initializing: false });
}

