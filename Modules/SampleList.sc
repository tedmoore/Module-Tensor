SampleListPlayer : MT_Module {
	var cb, synth, buf, <view;

	*getSynthName {
		arg nChans;
		^"MT_SampleListPlayer_Chans%".format(nChans).asSymbol;
	}

	*initClass {
		[1,2].do{
			arg nChans;
			SynthDef(SampleListPlayer.getSynthName(nChans),{
				arg outBus, gate = 1, pauseGate = 1, control_bus, buf;
				var rate, loop, reverse, vol, play;
				var sig, phs, env;

				# rate, loop, reverse, vol, play = In.kr(control_bus,5);

/*				rate.poll(label:"rate");
				loop.poll(label:"loop");
				reverse.poll(label:"reverse");
				vol.poll(label:"vol");
				play.poll(label:"play");*/

				env = play.lag(0.03);
				phs = Phasor.ar(
					trig: play,
					rate: rate * (reverse-0.5) * -2 * (env > 0),
					start: 0,
					end: BufFrames.kr(buf),
					resetPos: 0
				);

				// TODO: update the "playing" button to change to "stopped" if loop is off and it stops

				// phs.poll(label:"phs");
				sig = BufRd.ar(nChans,buf,phs,interpolation:4);
				// sig.poll(label:"sig");
				sig = sig * env;

				sig = SelectX.ar(loop.lag(0.03),[sig * EnvGen.kr(Env([0,1,1,0],[0.03,BufDur.kr(buf)-0.06,0.03]),play),sig]);

				sig = sig * vol.dbamp;
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);

				if(nChans == 1){ sig = sig.dup };

				Out.ar(outBus,sig);
			}).add;
		};
	}

	init {
		arg path, parent, outbus, target, action;
		var nChans;

		SoundFile.use(path,{ arg sf; nChans = sf.numChannels });

		cb = Bus.control(target.server,5);

		buf = Buffer.read(target.server,path);

		synth = Synth(SampleListPlayer.getSynthName(nChans),[\outBus,outbus,\control_bus,cb,\buf,buf],target);

		view = CompositeView(bounds:Rect(0,0,200,80));
		view.background_(Color.rand);

		this.addGui(StaticText().maxHeight_(20).string_(PathName(path).fileNameWithoutExtension.replace(" ","_")));

		MT_Toggle(
			parent: this,
			identifier: \play,
			states: [["Stopped",Color.black,Color.red],["Playing",Color.black,Color.green]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(4),synth)
		);

		MT_Button(
			parent: this,
			identifier: \remove,
			state: ["X",Color.black,Color.red],
			action: {parent.removePlayer(path)}
		);

		MT_Slider(
			parent: this,
			label: \vol,
			controlSpec: ControlSpec(-130.0,0.0,-3.0,0.1),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		// loop
		MT_Toggle(
			parent: this,
			identifier: \loop,
			states: [["No Loop",Color.black,Color.red],["Loop",Color.black,Color.green]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		// reverse
		MT_Toggle(
			parent: this,
			identifier: \reverse,
			states: [["Not Rev",Color.black,Color.red],["Reverse",Color.black,Color.green]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		MT_Slider(
			parent: this,
			label: \rate,
			controlSpec: ControlSpec(0.05,8,\exp),
			action: nil,
			initVal: 1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		view.layout = VLayout(*MT_Module.addGuisToList(guis));

		action.value(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		buf.free;
		synth.set(\gate,0);
		cb.free;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}

SampleList : MT_Module {

	var players, scroll_view;

	init {
		arg inBus_, outBus_, target, parent_, action;

		players = OrderedIdentityDictionary.new;

		// add
		MT_Button(
			parent: this,
			identifier: \add,
			state: ["ADD"],
			action: {
				Dialog.openPanel({
					arg path;
					case
					{path.isKindOf(String)}
					{
						this.addPlayer(path, outBus_, target, nil);
					}
					{path.isKindOf(Collection)}
					{
						path.do{
							arg p;
							this.addPlayer(p, outBus_, target, nil);
						};
					}
					{
						"SampleList:init Unknown class type passed to \"ADD\": %".format(path.class).warn;
					};
				},{"---Cancelled".warn},true);
			}
		);

		this.addGui(scroll_view = ScrollView());

		this.finishGUI;

		action.value(this);
	}

	reflow {
		var canvas = View();
		var views = players.collect{
			arg p;
			p.postln;
			p.view.postln;
			p.view;
		}.asArray;

		views.postln;

		canvas.layout = VLayout(*views);

		scroll_view.canvas = canvas;
	}

	addPlayer {
		arg path, outbus, target, action;
		var ext = PathName(path).extension;
		if((ext == "wav").or(ext == "aif").or(ext == "aiff")){
			players[path.asSymbol] = SampleListPlayer(path,this,outbus,target,action);
			this.reflow;
		}{
			"% this path is not an audio file: %".format(thisMethod,path).postln;
		};
	}

	removePlayer {
		arg path;
		"% path: %".format(thisMethod,path).postln;
		players[path.asSymbol].free;
		players[path.asSymbol] = nil;
		this.reflow;
	}

	free {
		players.do{ arg pl; pl.free };
		this.removeAssignmentsFromHIDManager;
		win.close;
	}

	run {
		arg bool;
		players.do{ arg pl; pl.run(bool) };
	}
}
