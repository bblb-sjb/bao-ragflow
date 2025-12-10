import { useCallback, useEffect, useRef, useState } from 'react';
import { resolveWebSocketUrl } from '../api/client';

type WsStatus = 'idle' | 'connecting' | 'open' | 'closed';

interface StreamHandlers {
  onChunk?: (chunk: string) => void;
  onDone?: () => void;
  onError?: (message: string) => void;
}

export const useWebSocketChat = (userId?: string) => {
  const [status, setStatus] = useState<WsStatus>('idle');
  const socketRef = useRef<WebSocket | null>(null);
  const handlersRef = useRef<StreamHandlers | null>(null);

  useEffect(() => {
    if (typeof window === 'undefined' || !userId) {
      setStatus('idle');
      return;
    }

    let cancelled = false;
    let reconnectTimer: ReturnType<typeof setTimeout> | null = null;

    const connect = () => {
      if (cancelled) {
        return;
      }

      const wsUrl = `${resolveWebSocketUrl()}/ws/chat`;
      setStatus('connecting');
      const socket = new WebSocket(wsUrl);
      socketRef.current = socket;

      socket.onopen = () => {
        if (cancelled) {
          socket.close();
          return;
        }
        setStatus('open');
      };

      socket.onclose = () => {
        if (cancelled) {
          return;
        }
        handlersRef.current = null;
        setStatus('closed');
        reconnectTimer = window.setTimeout(connect, 3000);
      };

      socket.onerror = () => {
        if (cancelled) {
          return;
        }
        handlersRef.current?.onError?.('WebSocket 连接异常');
        setStatus('closed');
      };

      socket.onmessage = (event) => {
        if (cancelled) {
          return;
        }
        try {
          const payload = JSON.parse(event.data);
          if (payload.type === 'chunk') {
            handlersRef.current?.onChunk?.(payload.content ?? '');
          } else if (payload.type === 'done') {
            handlersRef.current?.onDone?.();
          } else if (payload.type === 'error') {
            handlersRef.current?.onError?.(payload.message ?? '对话失败');
          }
        } catch {
          handlersRef.current?.onError?.('解析消息失败');
        }
      };
    };

    connect();

    return () => {
      cancelled = true;
      if (reconnectTimer) {
        clearTimeout(reconnectTimer);
      }

      handlersRef.current = null;
      const socket = socketRef.current;

      if (socket) {
        if (socket.readyState === WebSocket.CONNECTING) {
          const handleOpen = () => socket.close();
          socket.addEventListener('open', handleOpen, { once: true });
        } else if (socket.readyState === WebSocket.OPEN) {
          socket.close();
        }
      }

      socketRef.current = null;
      setStatus('idle');
    };
  }, [userId]);

  const sendMessage = useCallback(
    (content: string, handlers: StreamHandlers) => {
      if (!socketRef.current || socketRef.current.readyState !== WebSocket.OPEN || !userId) {
        return false;
      }
      handlersRef.current = handlers;
      socketRef.current.send(
        JSON.stringify({
          userId,
          message: content
        })
      );
      return true;
    },
    [userId]
  );

  return { status, sendMessage };
};

