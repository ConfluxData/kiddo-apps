#pragma once

#include <cctype>
#include <deque>
#include <string>

enum class GuardDecision { keep_going, complete, repetition };

// Bounded UTF-8 word-byte guard: accepts fragmented non-ASCII words without decoding or logging text.
class GenerationGuard {
public:
    GuardDecision accept(const std::string &piece) {
        for (unsigned char c : piece) {
            if (c == '\n' || c == '\r') {
                if (!line_overflow_ && ending(line_)) return GuardDecision::complete;
                line_.clear();
                line_overflow_ = false;
            } else if (line_.size() < 64) {
                line_ += static_cast<char>(c);
            } else {
                line_overflow_ = true;
            }
            if (c >= 128 || std::isalnum(c)) {
                if (word_.size() < 64) word_ += static_cast<char>(std::tolower(c));
            } else if (flush_word()) {
                return GuardDecision::repetition;
            }
        }
        // Wait for a line boundary or EOS; "The End" can still become "The Endless...".
        return GuardDecision::keep_going;
    }

    GuardDecision finish() {
        if (flush_word()) return GuardDecision::repetition;
        return !line_overflow_ && ending(line_) ? GuardDecision::complete : GuardDecision::keep_going;
    }

    static std::string strip_ending(const std::string &text) {
        size_t start = 0;
        while (start < text.size()) {
            const auto stop = text.find_first_of("\r\n", start);
            if (ending(text.substr(start, stop == std::string::npos ? stop : stop - start))) {
                auto result = text.substr(0, start);
                while (!result.empty() && std::isspace(static_cast<unsigned char>(result.back()))) result.pop_back();
                return result;
            }
            if (stop == std::string::npos) break;
            start = stop + 1;
        }
        return text;
    }

private:
    std::deque<std::string> words_;
    std::string word_;
    std::string line_;
    bool line_overflow_ = false;

    static bool ending(const std::string &line) {
        const auto first = line.find_first_not_of(" \t");
        if (first == std::string::npos) return false;
        const auto last = line.find_last_not_of(" \t.");
        if (last == std::string::npos || last < first) return false;
        auto normalized = line.substr(first, last - first + 1);
        for (char &c : normalized) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
        return normalized == "the end";
    }

    bool flush_word() {
        if (word_.empty()) return false;
        words_.push_back(word_);
        word_.clear();
        while (words_.size() > 384) words_.pop_front();
        const size_t n = words_.size();
        // Three consecutive copies of an 8–128 word passage, ignoring case/punctuation.
        for (size_t period = 8; period <= 128 && period * 3 <= n; ++period) {
            bool repeated = true;
            for (size_t i = 0; i < period; ++i) {
                if (words_[n - 1 - i] != words_[n - 1 - period - i] ||
                    words_[n - 1 - i] != words_[n - 1 - 2 * period - i]) {
                    repeated = false;
                    break;
                }
            }
            if (repeated) return true;
        }
        return false;
    }
};
