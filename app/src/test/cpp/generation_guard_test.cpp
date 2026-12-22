#include "generation_guard.h"
#include <iostream>
#include <stdexcept>

static void require(bool value, const char *message) {
    if (!value) throw std::runtime_error(message);
}

int main() {
    const std::string passage = "The dragon with curious eyes helped his friend plant flowers in the garden together. ";
    {
        GenerationGuard guard;
        require(guard.accept(passage) == GuardDecision::keep_going, "One passage is valid");
        require(guard.accept(passage) == GuardDecision::keep_going, "Two copies alone do not trip the guard");
        require(guard.accept(passage) == GuardDecision::repetition, "Third repeated passage must stop");
    }
    {
        GenerationGuard guard;
        const auto repeated = passage + passage + passage;
        bool stopped = false;
        for (char c : repeated) {
            if (guard.accept(std::string(1, c)) == GuardDecision::repetition) { stopped = true; break; }
        }
        require(stopped, "Token fragments must not evade repetition detection");
    }
    {
        GenerationGuard guard;
        guard.accept("ONE two three four five six seven eight. one TWO three four five six seven eight! ");
        require(guard.accept("one two THREE four five six seven eight") == GuardDecision::keep_going, "Last unfinished word waits for EOS");
        require(guard.finish() == GuardDecision::repetition, "EOS must flush the final word");
    }
    {
        GenerationGuard guard;
        require(guard.accept("Milo watered the garden. Tara brought seeds. The dragon shared a basket, then everyone went home happy.") == GuardDecision::keep_going,
            "Recurring characters in a normal story must pass");
        require(guard.accept("\nTHE ") == GuardDecision::keep_going, "Partial ending is not complete");
        require(guard.accept("END") == GuardDecision::keep_going, "Wait for a complete ending line");
        require(guard.accept("\n") == GuardDecision::complete, "Split ending marker completes story");
    }
    {
        GenerationGuard guard;
        require(guard.accept("They walked to the end of the garden.") == GuardDecision::keep_going, "Body phrase is not an ending marker");
        require(guard.accept("\nThe End.\ntrailing") == GuardDecision::complete, "Standalone ending with newline is recognized");
        require(GenerationGuard::strip_ending("Title\nA happy ending.\nThe End.\ntrailing") == "Title\nA happy ending.", "Remove marker and trailing output");
    }
    {
        GenerationGuard guard;
        require(guard.accept("The End") == GuardDecision::keep_going, "Ending prefix is not enough");
        require(guard.accept("less Garden\n") == GuardDecision::keep_going, "A title starting with Endless must pass");
        guard.accept("A complete short story.\nTHE END");
        require(guard.finish() == GuardDecision::complete, "Marker without final newline completes at EOS");
    }
    {
        GenerationGuard guard;
        std::string story;
        for (int i = 0; i < 2000; ++i) story += "word" + std::to_string(i) + " ";
        require(guard.accept(story) == GuardDecision::keep_going, "Unique long output must pass the bounded guard");
        require(GenerationGuard::strip_ending(story) == story, "Do not trim normal output");
    }
    {
        GenerationGuard guard;
        const std::string marathi = "एकदा छोटा ससा आणि त्याचे मित्र बागेमध्ये आनंदाने फुले लावत होते. ";
        require(guard.accept(marathi) == GuardDecision::keep_going, "One Marathi passage passes");
        require(guard.accept(marathi) == GuardDecision::keep_going, "Two Marathi passages wait");
        require(guard.accept(marathi) == GuardDecision::repetition, "Third Marathi passage stops");
    }
    {
        GenerationGuard guard;
        const std::string marathi = "एकदा छोटा ससा आणि त्याचे मित्र बागेमध्ये आनंदाने फुले लावत होते. ";
        bool stopped = false;
        for (char c : marathi + marathi + marathi) {
            if (guard.accept(std::string(1, c)) == GuardDecision::repetition) { stopped = true; break; }
        }
        require(stopped, "Fragmented UTF-8 bytes still detect repeated Marathi");
    }
    {
        GenerationGuard guard;
        require(guard.accept("छोटी गोष्ट\nमित्रांनी एकत्र बाग लावली आणि सगळे आनंदी झाले.\nTHE END\n") == GuardDecision::complete,
            "Marathi story completes with shared explicit marker");
    }
    std::cout << "PASS: 10 streaming repetition/completion cases\n";
}
