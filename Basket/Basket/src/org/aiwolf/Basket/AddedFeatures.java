package org.aiwolf.Basket;

import java.util.Deque;
import java.util.List;
import java.util.function.ToDoubleFunction;
import org.aiwolf.client.lib.*;
import org.aiwolf.common.data.*;

/**
 * Otsukilab-main の説得・被説得部分を抽出したもの。
 * 条件の追加・重複除去・投票先の補正はしない。
 * 参照元と対応箇所は同梱の変更説明.txtおよびreference_sourcesを参照。
 */
public final class AddedFeatures {
    public Agent mySeer;
    public Agent requestedVoteTarget;
    public String toBeAgreed;

    /** BasketBasePlayer.getRequestedVoteTarget と同じ解析。 */
    public static Agent getRequestedVoteTarget(String text, Agent me) {
        Content content = new Content(text);
        if (content.getTopic() == Topic.OPERATOR) {
            if (content.getOperator() == Operator.REQUEST) {
                if (content.getTarget() == Content.ANY || content.getTarget() == me) {
                    Content requested = content.getContentList().get(0);
                    if (requested.getTopic() == Topic.VOTE) {
                        return requested.getTarget();
                    }
                }
            }
        }
        return null;
    }

    /**
     * BasketVillager / BasketMedium の OPERATOR 分岐。
     * COの有無は調べない。AGREE以外のREQUESTでもmySeerを更新する。
     * 当日AGREEへの返答を先に予約し、その後、発言番号だけで参照先を探す。
     */
    public void receiveRequest(Deque<Content> talkQueue, Content content,
            Agent talker, Agent me, int day, List<Talk> talks,
            ToDoubleFunction<Agent> wolfProbability) {
        if (content.getTopic() == Topic.OPERATOR && content.getOperator() == Operator.REQUEST) {
            if (content.getTarget() == Content.ANY || content.getTarget() == me) {
                if (mySeer != null && talker != mySeer
                        && wolfProbability.applyAsDouble(talker) >= wolfProbability.applyAsDouble(mySeer)) {
                    return;
                }
                mySeer = talker;
                Content requested = content.getContentList().get(0);
                if (requested.getTopic() == Topic.AGREE && requested.getTalkDay() == day) {
                    Content agree = new Content(new AgreeContentBuilder(
                            TalkType.TALK, requested.getTalkDay(), requested.getTalkID()));
                    talkQueue.offer(agree);
                    for (int j = 0; j < talks.size(); j++) {
                        if (talks.get(j).getIdx() == requested.getTalkID()) {
                            requestedVoteTarget = getRequestedVoteTarget(talks.get(j).getText(), me);
                        }
                    }
                }
            }
        }
    }

    /** BasketSeer.chooseTalk の報告時の発言列。5人村初日のREQUEST重複も元のまま。 */
    public void enqueueSeerCampaign(Deque<Content> talkQueue, int numAgents,
            int day, Agent voteCandidate, Judge divination) {
        Content vote = new Content(new VoteContentBuilder(voteCandidate));
        if (numAgents == 5 && day == 1) {
            Content divined = new Content(new DivinedResultContentBuilder(voteCandidate, Species.WEREWOLF));
            talkQueue.offer(divined);
            talkQueue.offer(new Content(new BecauseContentBuilder(divined, vote)));
            talkQueue.offer(new Content(new RequestContentBuilder(Content.ANY, vote)));
        } else {
            Content divined = new Content(new DivinedResultContentBuilder(divination.getTarget(), divination.getResult()));
            talkQueue.offer(divined);
            Content estimate = new Content(new EstimateContentBuilder(voteCandidate, Role.WEREWOLF));
            talkQueue.offer(estimate);
            talkQueue.offer(new Content(new BecauseContentBuilder(estimate, vote)));
        }
        Content request = new Content(new RequestContentBuilder(Content.ANY, vote));
        talkQueue.offer(request);
        toBeAgreed = request.getText();
    }

    /** BasketPossessed の5人村・未報告の対抗占い師へ黒を出す分岐だけで呼ぶ。 */
    public void enqueuePossessedCampaign(Deque<Content> talkQueue, Agent target) {
        Content divined = new Content(new DivinedResultContentBuilder(target, Species.WEREWOLF));
        talkQueue.offer(divined);
        Content vote = new Content(new VoteContentBuilder(target));
        talkQueue.offer(new Content(new BecauseContentBuilder(divined, vote)));
        Content request = new Content(new RequestContentBuilder(Content.ANY, vote));
        talkQueue.offer(request);
        toBeAgreed = request.getText();
    }

    /** BasketSeer / BasketPossessed.update の自分のREQUEST検出。最初の一致で一度だけ予約。 */
    public void observeOwnRequest(Deque<Content> talkQueue, Talk talk, Agent me, int day) {
        if (talk.getAgent() == me && talk.getText().equals(toBeAgreed)) {
            Content agree = new Content(new AgreeContentBuilder(TalkType.TALK, day, talk.getIdx()));
            talkQueue.offer(new Content(new RequestContentBuilder(Content.ANY, agree)));
            toBeAgreed = null;
        }
    }
}
