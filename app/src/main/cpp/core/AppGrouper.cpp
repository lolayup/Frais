#include "AppGrouper.hpp"

namespace frais {
    std::vector<GroupData> AppGrouper::groupAndSort(const std::vector<AppData>& apps) {
        std::map<int, GroupData> groups;

        for (const auto& app : apps) {
            auto& group = groups[app.primaryTagId];
            group.tagId = app.primaryTagId;
            group.appIndices.push_back(app.index);
            if (app.usageTime > group.maxUsageTime) {
                group.maxUsageTime = app.usageTime;
            }
        }

        std::vector<GroupData> result;
        result.reserve(groups.size());
        for (auto& pair : groups) {
            result.push_back(std::move(pair.second));
        }

        // Sort groups by max usage time descending
        // This ensures the most used folders align to the left/top
        std::sort(result.begin(), result.end(), [](const GroupData& a, const GroupData& b) {
            if (a.maxUsageTime != b.maxUsageTime) {
                return a.maxUsageTime > b.maxUsageTime;
            }
            return a.tagId < b.tagId; // Stable fallback
        });

        return result;
    }
}
