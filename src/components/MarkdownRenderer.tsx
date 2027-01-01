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
    <div className="my-3 overflow-hidden rounded-2xl border border-[#D4DDD6] dark:border-[#2E3631] bg-[#F1F5F2] dark:bg-[#121614]">
      <div className="flex items-center justify-between px-4 py-2 border-b border-[#D4DDD6] dark:border-[#2E3631] bg-[#E8EFEA] dark:bg-[#181D1A]">
        <span className="font-mono text-xs text-[#46534B] dark:text-[#9AA89F]">
          {language || 'code'}
        </span>
        <button
          type="button"
          onClick={handleCopy}
          className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg text-xs font-medium text-[#2A372F] dark:text-[#C8D4CC] hover:bg-[#DCE6DF] dark:hover:bg-[#252C28] transition-colors whitespace-nowrap shrink-0"
          aria-label="Copy code block"
        >
          {copied ? (
            <>
              <Check className="w-3.5 h-3.5 text-[#1B5E4B] dark:text-[#7BD9B3]" />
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
      <pre className="p-4 overflow-x-auto text-[13px] leading-relaxed font-mono text-[#181D1A] dark:text-[#E2E8E4]">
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
    <div className="markdown-body text-[15px] leading-[1.65] text-[#181D1A] dark:text-[#E3E8E4] break-words space-y-2.5">
      <ReactMarkdown
        remarkPlugins={[remarkGfm]}
        components={{
          p({ children }) {
            return <p className="leading-[1.65]">{children}</p>;
          },
          h1({ children }) {
            return (
              <h1 className="font-display text-lg font-semibold mt-4 mb-1.5 text-[#101613] dark:text-[#F1F5F2]">
                {children}
              </h1>
            );
          },
          h2({ children }) {
            return (
              <h2 className="font-display text-base font-semibold mt-3.5 mb-1 text-[#101613] dark:text-[#F1F5F2]">
                {children}
              </h2>
            );
          },
          h3({ children }) {
            return (
              <h3 className="font-display text-[15px] font-semibold mt-3 mb-1 text-[#101613] dark:text-[#F1F5F2]">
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
              <strong className="font-semibold text-[#0E1511] dark:text-white">
                {children}
              </strong>
            );
          },
          em({ children }) {
            return <em className="italic">{children}</em>;
          },
          blockquote({ children }) {
            return (
              <blockquote className="my-2.5 rounded-xl bg-[#F1F5F2] dark:bg-[#232925] px-4 py-2.5 text-[#38443D] dark:text-[#BCC7C0]">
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
                className="text-[#1B5E4B] dark:text-[#7BD9B3] underline underline-offset-2 hover:opacity-80"
              >
                {children}
              </a>
            );
          },
          table({ children }) {
            return (
              <div className="my-3 overflow-x-auto rounded-xl border border-[#D4DDD6] dark:border-[#2E3631]">
                <table className="w-full text-left text-sm border-collapse">
                  {children}
                </table>
              </div>
            );
          },
          th({ children }) {
            return (
              <th className="px-3 py-2 font-medium bg-[#EFF3EF] dark:bg-[#232925] border-b border-[#D4DDD6] dark:border-[#2E3631]">
                {children}
              </th>
            );
          },
          td({ children }) {
            return (
              <td className="px-3 py-2 border-b border-[#E6ECE7] dark:border-[#262D28] tabular-nums">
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
                className="px-1.5 py-0.5 rounded-md bg-[#E8EFEA] dark:bg-[#262D29] text-[#114234] dark:text-[#9CE5C6] font-mono text-[13px]"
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
