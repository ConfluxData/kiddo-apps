#include "story_engine.h"
#include <fstream>
#include <iostream>
#include <iterator>
#include <sys/resource.h>

std::string read(const std::string &path) {
    std::ifstream input(path, std::ios::binary);
    if (!input) throw std::runtime_error("Missing smoke fixture: " + path);
    return std::string(std::istreambuf_iterator<char>(input), {});
}
int main(int argc, char **argv) {
    if (argc != 5) return 2;
    try {
        const auto started = story_engine::Clock::now();
        story_engine::reset();
        const auto result = story_engine::generate(argv[1], read(argv[2]), read(argv[3]), 4096);
        std::ofstream output(argv[4], std::ios::binary);
        output.write(result.data(), result.size());
        if (!output) throw std::runtime_error("Cannot save smoke result");
        struct rusage usage{};
        getrusage(RUSAGE_SELF, &usage);
        std::cout << "complete=" << (result[0] == '\0') << " tokens=" << story_engine::generated_tokens.load()
            << " seconds=" << std::chrono::duration_cast<std::chrono::seconds>(story_engine::Clock::now() - started).count()
            << " peak_rss_kib=" << usage.ru_maxrss << "\n";
        return result[0] == '\0' ? 0 : 1;
    } catch (const std::exception &e) {
        std::cerr << e.what() << "\n";
        return 1;
    }
}
