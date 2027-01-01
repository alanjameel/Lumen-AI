import React, { useState } from 'react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import { Check, Copy } from 'lucide-react';

interface CodeBlockProps {
  language: string;
  code: string;
}

function CodeBlock({ language, code }: CodeBlockProps) {
  const [copied, setCopied] = useState(false);

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(code);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      // Fallback ignored if clipboard unavailable
    }
  };

  return (
    <div className="my-3 overflow-hidden rounded-2xl border border-black/8 dark:border-white/12 bg-white/60 dark:bg-[#0A101C]/75">
      <div className="flex items-center justify-between px-4 py-2 border-b border-black/8 dark:border-white/10 bg-black/[0.03] dark:bg-white/[0.04]">
        <span className="font-mono text-xs text-[#526074] dark:text-[#9AA8BC]">
          {language || 'code'}
        </span>
        <button
          type="button"
          onClick={handleCopy}
          className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg text-xs font-medium text-[#2A394D] dark:text-[#CBD6E6] hover:bg-black/6 dark:hover:bg-white/10 transition-colors whitespace-nowrap shrink-0"
          aria-label="Copy code block"
        >
          {copied ? (
            <>
              <Check className="w-3.5 h-3.5 text-[#007AFF] dark:text-[#4EA8FF]" />
              <span>Copied</span>
            </>
          ) : (
            <>
              <Copy className="w-3.5 h-3.5" />
              <span>Copy</span>
            </>
          )}
        </button>
      </div>
      <pre className="p-4 overflow-x-auto text-[13px] leading-relaxed font-mono text-[#0E1420] dark:text-[#E6EDF7]">
        <code>{code}</code>
      </pre>
    </div>
  );
}

interface MarkdownRendererProps {
  content: string;
}

export const MarkdownRenderer = React.memo(function MarkdownRenderer({
  content,
}: MarkdownRendererProps) {
  return (
    <div className="markdown-body text-[15px] leading-[1.65] text-[#0E1420] dark:text-[#EDF2FA] break-words space-y-2.5">
      <ReactMarkdown
        remarkPlugins={[remarkGfm]}
        components={{
          p({ children }) {
            return <p className="leading-[1.65]">{children}</p>;
          },
          h1({ children }) {
            return (
              <h1 className="font-display text-lg font-semibold mt-4 mb-1.5 text-[#0A101A] dark:text-white">
                {children}
              </h1>
            );
          },
          h2({ children }) {
            return (
              <h2 className="font-display text-base font-semibold mt-3.5 mb-1 text-[#0A101A] dark:text-white">
                {children}
              </h2>
            );
          },
          h3({ children }) {
            return (
              <h3 className="font-display text-[15px] font-semibold mt-3 mb-1 text-[#0A101A] dark:text-white">
                {children}
              </h3>
            );
          },
          ul({ children }) {
            return <ul className="list-disc pl-5 space-y-1.5 my-2">{children}</ul>;
          },
          ol({ children }) {
            return <ol className="list-decimal pl-5 space-y-1.5 my-2">{children}</ol>;
          },
          li({ children }) {
            return <li className="leading-[1.6]">{children}</li>;
          },
          strong({ children }) {
            return (
              <strong className="font-semibold text-[#080D16] dark:text-white">
                {children}
              </strong>
            );
          },
          em({ children }) {
            return <em className="italic">{children}</em>;
          },
          blockquote({ children }) {
            return (
              <blockquote className="my-2.5 rounded-xl bg-black/[0.04] dark:bg-white/[0.06] px-4 py-2.5 text-[#3B4A5F] dark:text-[#BECBDB]">
                {children}
              </blockquote>
            );
          },
          a({ href, children }) {
            return (
              <a
                href={href}
                target="_blank"
                rel="noopener noreferrer"
                className="text-[#007AFF] dark:text-[#4EA8FF] underline underline-offset-2 hover:opacity-80"
              >
                {children}
              </a>
            );
          },
          table({ children }) {
            return (
              <div className="my-3 overflow-x-auto rounded-xl border border-black/10 dark:border-white/12">
                <table className="w-full text-left text-sm border-collapse">
                  {children}
                </table>
              </div>
            );
          },
          th({ children }) {
            return (
              <th className="px-3 py-2 font-medium bg-black/[0.04] dark:bg-white/[0.06] border-b border-black/10 dark:border-white/12">
                {children}
              </th>
            );
          },
          td({ children }) {
            return (
              <td className="px-3 py-2 border-b border-black/6 dark:border-white/8 tabular-nums">
                {children}
              </td>
            );
          },
          pre({ children }) {
            return <>{children}</>;
          },
          code({ className, children, ...props }) {
            const match = /language-([\w-]+)/.exec(className || '');
            const text = String(children).replace(/\n$/, '');
            const isMultiline = Boolean(match) || text.includes('\n');

            if (isMultiline) {
              return <CodeBlock language={match ? match[1] : ''} code={text} />;
            }

            return (
              <code
                className="px-1.5 py-0.5 rounded-md bg-[#007AFF]/10 dark:bg-[#38A0FF]/18 text-[#0055B3] dark:text-[#8EC8FF] font-mono text-[13px]"
                {...props}
              >
                {children}
              </code>
            );
          },
        }}
      >
        {content}
      </ReactMarkdown>
    </div>
  );
});
